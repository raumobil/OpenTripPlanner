package org.opentripplanner.apis.gtfs.datafetchers;

import static org.opentripplanner.framework.graphql.GraphQLUtils.getLocale;

import graphql.relay.Relay;
import graphql.schema.DataFetcher;
import graphql.schema.DataFetchingEnvironment;
import java.time.Instant;
import java.time.OffsetDateTime;
import javax.annotation.Nullable;
import org.opentripplanner.apis.gtfs.generated.GraphQLDataFetchers;
import org.opentripplanner.apis.gtfs.generated.GraphQLTypes.GraphQLVirtualRentalStationForecastsArgs;
import org.opentripplanner.service.vehiclerental.model.Forecast;
import org.opentripplanner.service.vehiclerental.model.VirtualRentalStation;

public class VirtualRentalStationImpl implements GraphQLDataFetchers.GraphQLVirtualRentalStation {

  @Override
  public DataFetcher<Iterable<Forecast>> forecasts() {
    return environment -> {
      var args = new GraphQLVirtualRentalStationForecastsArgs(environment.getArguments());
      return getSource(environment).forecasts(
        toInstant(args.getGraphQLFrom()),
        toInstant(args.getGraphQLUntil())
      );
    };
  }

  @Override
  public DataFetcher<Relay.ResolvedGlobalId> id() {
    return environment ->
      new Relay.ResolvedGlobalId("VirtualRentalStation", getSource(environment).id().toString());
  }

  @Override
  public DataFetcher<Double> lat() {
    return environment -> getSource(environment).latitude();
  }

  @Override
  public DataFetcher<Double> lon() {
    return environment -> getSource(environment).longitude();
  }

  @Override
  public DataFetcher<String> name() {
    return environment -> getSource(environment).name().toString(getLocale(environment));
  }

  @Override
  public DataFetcher<String> stationId() {
    return environment -> getSource(environment).id().toString();
  }

  @Nullable
  private static Instant toInstant(@Nullable OffsetDateTime time) {
    return time == null ? null : time.toInstant();
  }

  private VirtualRentalStation getSource(DataFetchingEnvironment environment) {
    return environment.getSource();
  }
}
