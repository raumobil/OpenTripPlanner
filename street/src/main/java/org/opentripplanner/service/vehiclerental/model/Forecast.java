package org.opentripplanner.service.vehiclerental.model;

import java.time.Instant;
import java.util.Objects;
import javax.annotation.Nullable;

/**
 * Forecast for a {@link VirtualRentalStation}: the probability in percent (0-100) that at least
 * one vehicle is available at the station in the time interval [{@code from}, {@code to}).
 */
public record Forecast(Instant from, Instant to, int probability) {
  public Forecast {
    Objects.requireNonNull(from);
    Objects.requireNonNull(to);
    if (!to.isAfter(from)) {
      throw new IllegalArgumentException("'to' must be after 'from': " + from + " - " + to);
    }
    if (probability < 0 || probability > 100) {
      throw new IllegalArgumentException("probability must be in [0, 100]: " + probability);
    }
  }

  /** Returns true if the given time is within [{@code from}, {@code to}). */
  public boolean covers(Instant time) {
    return !time.isBefore(from) && !time.isAfter(to);
  }

  /**
   * Returns true if this forecast overlaps with the time range [{@code rangeFrom},
   * {@code rangeUntil}). A {@code null} bound means the range is open on that side.
   */
  public boolean overlaps(@Nullable Instant rangeFrom, @Nullable Instant rangeUntil) {
    final boolean endsAfterFrom = rangeFrom == null || to.isAfter(rangeFrom);
    final boolean startsBeforeUntil = rangeUntil == null || from.isBefore(rangeUntil);
    return endsAfterFrom && startsBeforeUntil;
  }
}
