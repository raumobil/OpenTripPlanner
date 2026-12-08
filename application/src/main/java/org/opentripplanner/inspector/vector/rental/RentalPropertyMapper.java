package org.opentripplanner.inspector.vector.rental;

import static org.opentripplanner.inspector.vector.KeyValue.kv;

import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import org.opentripplanner.apis.support.mapping.PropertyMapper;
import org.opentripplanner.inspector.vector.KeyValue;
import org.opentripplanner.service.vehiclerental.model.Forecast;
import org.opentripplanner.service.vehiclerental.model.VehicleRentalPlace;
import org.opentripplanner.service.vehiclerental.model.VehicleRentalStation;
import org.opentripplanner.service.vehiclerental.model.VehicleRentalVehicle;
import org.opentripplanner.service.vehiclerental.model.VirtualRentalStation;
import org.opentripplanner.utils.collection.ListUtils;

class RentalPropertyMapper extends PropertyMapper<VehicleRentalPlace> {

  private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern(
    "yyyy-MM-dd HH:mm"
  );
  private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

  /** Time zone used to display forecast intervals. */
  private final ZoneId zoneId;

  RentalPropertyMapper() {
    this(ZoneId.systemDefault());
  }

  RentalPropertyMapper(ZoneId zoneId) {
    this.zoneId = zoneId;
  }

  @Override
  protected Collection<KeyValue> map(VehicleRentalPlace input) {
    var base = List.of(
      kv("class", input.getClass().getSimpleName()),
      kv("id", input.id()),
      kv("network", input.network()),
      kv("vehiclesAvailable", input.vehiclesAvailable()),
      kv("spacesAvailable", input.spacesAvailable())
    );

    if (input instanceof VehicleRentalVehicle vehicle) {
      var props = List.of(
        kv("formFactor", vehicle.vehicleType().formFactor()),
        kv("isReserved", vehicle.isReserved()),
        kv("isDisabled", vehicle.isDisabled())
      );
      return ListUtils.combine(base, props);
    } else if (input instanceof VehicleRentalStation station) {
      var props = List.of(
        kv("isRenting", station.isRenting()),
        kv("isReturning", station.isReturning())
      );
      return ListUtils.combine(base, props);
    } else if (input instanceof VirtualRentalStation station) {
      var props = new ArrayList<KeyValue>();
      for (var forecast : station.forecasts()) {
        props.add(kv("forecast " + formatInterval(forecast), forecast.probability() + "%"));
      }
      return ListUtils.combine(base, props);
    }
    return base;
  }

  /**
   * Formats the interval as "2026-11-06 10:00-11:00". If the interval ends on another day the end
   * date is included as well.
   */
  private String formatInterval(Forecast forecast) {
    var from = forecast.from().atZone(zoneId);
    var to = forecast.to().atZone(zoneId);
    var sameDay =
      from.toLocalDate().equals(to.toLocalDate()) ||
      (to.toLocalTime().equals(LocalTime.MIDNIGHT) &&
        from.toLocalDate().plusDays(1).equals(to.toLocalDate()));
    return DATE_TIME.format(from) + "-" + (sameDay ? TIME.format(to) : DATE_TIME.format(to));
  }
}
