package org.opentripplanner.updater.vehicle_rental.datasources.gbfs.v3_2_RC3;

import static org.opentripplanner.updater.vehicle_rental.datasources.gbfs.v3_2_RC3.GbfsFeedMapper.localizedString;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import javax.annotation.Nullable;
import org.mobilitydata.gbfs.v3_2_RC3.station_information.GBFSName;
import org.mobilitydata.gbfs.v3_2_RC3.station_information.GBFSRentalUris;
import org.mobilitydata.gbfs.v3_2_RC3.station_information.GBFSStation;
import org.mobilitydata.gbfs.v3_2_RC3.virtual_station_probabilites.GBFSSlot;
import org.mobilitydata.gbfs.v3_2_RC3.virtual_station_probabilites.GBFSVirtualStation;
import org.opentripplanner.core.model.id.FeedScopedId;
import org.opentripplanner.service.vehiclerental.model.Forecast;
import org.opentripplanner.service.vehiclerental.model.RentalVehicleType;
import org.opentripplanner.service.vehiclerental.model.VehicleRentalStationUris;
import org.opentripplanner.service.vehiclerental.model.VehicleRentalSystem;
import org.opentripplanner.service.vehiclerental.model.VirtualRentalStation;
import org.opentripplanner.street.model.RentalFormFactor;
import org.opentripplanner.updater.vehicle_rental.datasources.gbfs.support.UnknownVehicleTypeFilter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Maps a GBFS station_information entry together with its virtual station to a
 * {@link VirtualRentalStation}. Virtual stations have no real-time status, so there is no
 * station_status counterpart to this mapper.
 */
class GbfsVirtualRentalStationMapper {

  private static final Logger LOG = LoggerFactory.getLogger(GbfsVirtualRentalStationMapper.class);

  private final VehicleRentalSystem system;
  private final RentalFormFactor formFactor;
  private final Map<String, List<GBFSVirtualStation>> virtualByStationsById;
  private final Map<String, RentalVehicleType> vehicleTypes;
  private final boolean allowKeepingRentedVehicleAtDestination;
  private final UnknownVehicleTypeFilter vehicleTypeFilter;

  /**
   * @param virtualByStationsById virtual stations keyed by the station_id of the corresponding
   *                              station_information entry.
   */
  public GbfsVirtualRentalStationMapper(
    VehicleRentalSystem system,
    RentalFormFactor formFactor,
    Map<String, List<GBFSVirtualStation>> virtualByStationsById,
    Map<String, RentalVehicleType> vehicleTypes,
    boolean allowKeepingRentedVehicleAtDestination
  ) {
    this.system = Objects.requireNonNull(system);
    this.formFactor = Objects.requireNonNull(formFactor);
    this.virtualByStationsById = Objects.requireNonNull(virtualByStationsById);
    this.vehicleTypes = vehicleTypes;
    this.allowKeepingRentedVehicleAtDestination = allowKeepingRentedVehicleAtDestination;
    this.vehicleTypeFilter = new UnknownVehicleTypeFilter(vehicleTypes);
  }

  /**
   * Returns a {@link VirtualRentalStation} for the given station, or {@code null} if the station
   * is invalid or has no valid forecast. One {@link Forecast} is created for each interval of each
   * slot. If there are several virtual stations for the station, the forecasts of all of them are
   * combined.
   */
  @Nullable
  public VirtualRentalStation mapStationInformation(GBFSStation station) {
    if (!GbfsStationInformationMapper.isValid(station)) {
      LOG.debug(
        "GBFS station for {} system has issues with required fields: \n{}",
        system.systemId(),
        station
      );
      return null;
    }

    var virtualStations = virtualByStationsById.get(station.getStationId());
    if (virtualStations == null || virtualStations.isEmpty()) {
      return null;
    }

    var forecasts = new ArrayList<Forecast>();
    for (var virtualStation : virtualStations) {
      if (virtualStation.getSlots() == null) {
        continue;
      }
      for (var slot : virtualStation.getSlots()) {
        forecasts.addAll(mapSlot(station.getStationId(), slot));
      }
    }
    if (forecasts.isEmpty()) {
      LOG.debug(
        "Virtual station of GBFS station {} in {} system has no valid forecast",
        station.getStationId(),
        system.systemId()
      );
      return null;
    }
    forecasts.sort(Comparator.comparing(Forecast::from));

    return new VirtualRentalStation(
      new FeedScopedId(system.systemId(), station.getStationId()),
      localizedString(station.getName(), GBFSName::getLanguage, GBFSName::getText),
      station.getLon(),
      station.getLat(),
      formFactor,
      forecasts,
      system,
      mapRentalUris(station.getRentalUris()),
      allowKeepingRentedVehicleAtDestination
    );
  }

  private static boolean isValidProbability(@Nullable Integer probability) {
    return (probability != null && probability >= 0 && probability <= 100);
  }

  /**
   * Creates one {@link Forecast} per interval of the slot. The n-th probability applies to
   * [start_time + n * interval, start_time + (n + 1) * interval), capped at end_time. Values
   * beyond end_time and invalid probabilities are skipped.
   */
  private List<Forecast> mapSlot(String stationId, GBFSSlot slot) {
    if (
      slot.getStartTime() == null || slot.getEndTime() == null || slot.getProbabilities() == null
    ) {
      LOG.debug("Slot of virtual station {} has missing fields: {}", stationId, slot);
      return List.of();
    }
    var interval = parseInterval(slot.getInterval());
    if (interval == null) {
      LOG.debug(
        "Slot of virtual station {} has an invalid interval: {}",
        stationId,
        slot.getInterval()
      );
      return List.of();
    }
    var start = slot.getStartTime().toInstant();
    var end = slot.getEndTime().toInstant();

    var result = new ArrayList<Forecast>();
    var probabilities = slot.getProbabilities();
    for (int i = 0; i < probabilities.size(); i++) {
      var from = start.plus(interval.multipliedBy(i));
      if (!from.isBefore(end)) {
        LOG.debug(
          "Slot of virtual station {} has more probabilities than intervals, ignoring {} values",
          stationId,
          probabilities.size() - i
        );
        break;
      }
      var probability = probabilities.get(i);
      if (!isValidProbability(probability)) {
        LOG.debug("Virtual station {} has an invalid probability: {}", stationId, probability);
        continue;
      }
      var to = from.plus(interval);
      result.add(new Forecast(from, to.isAfter(end) ? end : to, probability));
    }
    return result;
  }

  /**
   * Converts the interval in minutes to a {@link Duration}. Returns {@code null} if the value is
   * missing or not positive.
   */
  @Nullable
  static Duration parseInterval(@Nullable Integer intervalMinutes) {
    if (intervalMinutes == null || intervalMinutes <= 0) {
      return null;
    }
    return Duration.ofMinutes(intervalMinutes);
  }

  @Nullable
  private static VehicleRentalStationUris mapRentalUris(@Nullable GBFSRentalUris rentalUris) {
    if (rentalUris == null) {
      return null;
    }
    return VehicleRentalStationUris.of()
      .withAndroid(rentalUris.getAndroid())
      .withIos(rentalUris.getIos())
      .withWeb(rentalUris.getWeb())
      .build();
  }
}
