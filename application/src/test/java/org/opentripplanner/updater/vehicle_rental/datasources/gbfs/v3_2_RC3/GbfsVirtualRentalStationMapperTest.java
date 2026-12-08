package org.opentripplanner.updater.vehicle_rental.datasources.gbfs.v3_2_RC3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.mobilitydata.gbfs.v3_2_RC3.station_information.GBFSName;
import org.mobilitydata.gbfs.v3_2_RC3.station_information.GBFSStation;
import org.mobilitydata.gbfs.v3_2_RC3.virtual_station_probabilites.GBFSSlot;
import org.mobilitydata.gbfs.v3_2_RC3.virtual_station_probabilites.GBFSVirtualStation;
import org.opentripplanner.core.model.i18n.I18NString;
import org.opentripplanner.service.vehiclerental.model.Forecast;
import org.opentripplanner.service.vehiclerental.model.VehicleRentalSystem;
import org.opentripplanner.street.model.RentalFormFactor;

class GbfsVirtualRentalStationMapperTest {

  private static final String STATION_ID = "001";
  private static final VehicleRentalSystem SYSTEM = new VehicleRentalSystem(
    "test-system",
    I18NString.of("Test System"),
    I18NString.of("Test"),
    I18NString.of("Test Operator"),
    "https://example.com"
  );
  private static final Instant START = Instant.parse("2026-11-06T09:00:00Z");

  @Test
  void oneForecastPerInterval() {
    var slot = slot(START, START.plus(Duration.ofHours(3)), 60, List.of(54, 64, 70));

    var station = map(slot);

    assertNotNull(station);
    assertEquals(
      List.of(
        new Forecast(START, START.plus(Duration.ofHours(1)), 54),
        new Forecast(START.plus(Duration.ofHours(1)), START.plus(Duration.ofHours(2)), 64),
        new Forecast(START.plus(Duration.ofHours(2)), START.plus(Duration.ofHours(3)), 70)
      ),
      station.forecasts()
    );
  }

  @Test
  void forecastsOfSeveralSlotsAreCombinedAndSorted() {
    var second = slot(
      START.plus(Duration.ofHours(1)),
      START.plus(Duration.ofHours(2)),
      60,
      List.of(20)
    );
    var first = slot(START, START.plus(Duration.ofHours(1)), 60, List.of(10));

    var station = map(second, first);

    assertNotNull(station);
    assertEquals(List.of(10, 20), station.forecasts().stream().map(Forecast::probability).toList());
  }

  @Test
  void lastIntervalIsCappedAtEndTimeAndSurplusValuesAreIgnored() {
    var end = START.plus(Duration.ofMinutes(90));
    var slot = slot(START, end, 60, List.of(10, 20, 30));

    var station = map(slot);

    assertNotNull(station);
    assertEquals(2, station.forecasts().size());
    assertEquals(end, station.forecasts().get(1).to());
  }

  @Test
  void invalidProbabilitiesAreSkipped() {
    var slot = slot(START, START.plus(Duration.ofHours(2)), 60, List.of(101, 50));

    var station = map(slot);

    assertNotNull(station);
    assertEquals(
      List.of(new Forecast(START.plus(Duration.ofHours(1)), START.plus(Duration.ofHours(2)), 50)),
      station.forecasts()
    );
  }

  @Test
  void stationWithoutValidForecastIsDropped() {
    assertNull(map(slot(START, START.plus(Duration.ofHours(1)), 0, List.of(50))));
  }

  @Test
  void parseInterval() {
    assertEquals(Duration.ofMinutes(15), GbfsVirtualRentalStationMapper.parseInterval(15));
    assertNull(GbfsVirtualRentalStationMapper.parseInterval(0));
    assertNull(GbfsVirtualRentalStationMapper.parseInterval(-60));
    assertNull(GbfsVirtualRentalStationMapper.parseInterval(null));
  }

  private static org.opentripplanner.service.vehiclerental.model.VirtualRentalStation map(
    GBFSSlot... slots
  ) {
    var virtualStation = new GBFSVirtualStation()
      .withStationId(STATION_ID)
      .withVehicleTypesAvailable(List.of("bike"))
      .withSlots(List.of(slots));
    var mapper = new GbfsVirtualRentalStationMapper(
      SYSTEM,
      RentalFormFactor.BICYCLE,
      Map.of(STATION_ID, List.of(virtualStation)),
      Map.of(),
      false
    );
    var station = new GBFSStation()
      .withStationId(STATION_ID)
      .withName(List.of(new GBFSName().withText("Station").withLanguage("de")))
      .withLat(49.0)
      .withLon(8.4);
    return mapper.mapStationInformation(station);
  }

  private static GBFSSlot slot(Instant start, Instant end, int interval, List<Integer> values) {
    return new GBFSSlot()
      .withVehicleTypeId("bike")
      .withStartTime(Date.from(start))
      .withEndTime(Date.from(end))
      .withInterval(interval)
      .withProbabilities(values);
  }
}
