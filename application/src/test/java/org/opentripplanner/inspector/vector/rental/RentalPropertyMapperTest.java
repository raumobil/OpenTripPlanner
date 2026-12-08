package org.opentripplanner.inspector.vector.rental;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.opentripplanner.inspector.vector.KeyValue.kv;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.opentripplanner.core.model.i18n.I18NString;
import org.opentripplanner.core.model.id.FeedScopedId;
import org.opentripplanner.service.vehiclerental.model.Forecast;
import org.opentripplanner.service.vehiclerental.model.TestFreeFloatingRentalVehicleBuilder;
import org.opentripplanner.service.vehiclerental.model.TestVehicleRentalStationBuilder;
import org.opentripplanner.service.vehiclerental.model.VirtualRentalStation;
import org.opentripplanner.street.model.RentalFormFactor;

class RentalPropertyMapperTest {

  private static final RentalPropertyMapper MAPPER = new RentalPropertyMapper();

  @Test
  void mapStation() {
    var station = TestVehicleRentalStationBuilder.of().build();
    var result = MAPPER.map(station);
    assertEquals(
      List.of(
        kv("class", "VehicleRentalStation"),
        kv("id", "Network-1:FooStation"),
        kv("network", "Network-1"),
        kv("vehiclesAvailable", 10),
        kv("spacesAvailable", 10),
        kv("isRenting", false),
        kv("isReturning", false)
      ),
      result
    );
  }

  @Test
  void mapVehicle() {
    var vehicle = TestFreeFloatingRentalVehicleBuilder.of().build();
    var result = MAPPER.map(vehicle);
    assertEquals(
      List.of(
        kv("class", "VehicleRentalVehicle"),
        kv("id", "Network-1:free-floating-bicycle"),
        kv("network", "Network-1"),
        kv("vehiclesAvailable", 1),
        kv("spacesAvailable", 0),
        kv("formFactor", "BICYCLE"),
        kv("isReserved", false),
        kv("isDisabled", false)
      ),
      result
    );
  }

  @Test
  void mapVirtualStation() {
    var t = Instant.parse("2026-11-06T09:00:00Z");
    var station = new VirtualRentalStation(
      new FeedScopedId("Network-1", "001"),
      I18NString.of("Virtual"),
      8.4,
      49.0,
      RentalFormFactor.BICYCLE,
      List.of(
        new Forecast(t, t.plusSeconds(3600), 54),
        new Forecast(
          Instant.parse("2026-11-06T22:00:00Z"),
          Instant.parse("2026-11-06T23:00:00Z"),
          30
        ),
        new Forecast(
          Instant.parse("2026-11-06T23:00:00Z"),
          Instant.parse("2026-11-07T00:30:00Z"),
          20
        )
      ),
      null,
      null,
      false
    );
    var result = new RentalPropertyMapper(ZoneId.of("Europe/Berlin")).map(station);
    assertEquals(
      List.of(
        kv("class", "VirtualRentalStation"),
        kv("id", "Network-1:001"),
        kv("network", "Network-1"),
        kv("vehiclesAvailable", 1),
        kv("spacesAvailable", 0),
        kv("forecast 2026-11-06 10:00-11:00", "54%"),
        kv("forecast 2026-11-06 23:00-00:00", "30%"),
        kv("forecast 2026-11-07 00:00-01:30", "20%")
      ),
      result
    );
  }
}
