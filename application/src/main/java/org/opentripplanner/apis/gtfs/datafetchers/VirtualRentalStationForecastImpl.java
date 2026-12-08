package org.opentripplanner.apis.gtfs.datafetchers;

import graphql.schema.DataFetcher;
import graphql.schema.DataFetchingEnvironment;
import java.time.Instant;
import java.time.OffsetDateTime;
import org.opentripplanner.apis.gtfs.GraphQLRequestContext;
import org.opentripplanner.apis.gtfs.generated.GraphQLDataFetchers;
import org.opentripplanner.service.vehiclerental.model.Forecast;

public class VirtualRentalStationForecastImpl
  implements GraphQLDataFetchers.GraphQLVirtualRentalStationForecast {

  @Override
  public DataFetcher<OffsetDateTime> end() {
    return environment -> toOffsetDateTime(environment, getSource(environment).to());
  }

  @Override
  public DataFetcher<Integer> probability() {
    return environment -> getSource(environment).probability();
  }

  @Override
  public DataFetcher<OffsetDateTime> start() {
    return environment -> toOffsetDateTime(environment, getSource(environment).from());
  }

  private static OffsetDateTime toOffsetDateTime(
    DataFetchingEnvironment environment,
    Instant time
  ) {
    GraphQLRequestContext context = environment.getContext();
    return OffsetDateTime.ofInstant(time, context.transitService().getTimeZone());
  }

  private Forecast getSource(DataFetchingEnvironment environment) {
    return environment.getSource();
  }
}
