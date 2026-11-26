
package com.example.loadtest;

import io.gatling.javaapi.core.*;
import io.gatling.javaapi.http.*;

import java.time.Duration;

import static io.gatling.javaapi.core.CoreDsl.*;
import static io.gatling.javaapi.http.HttpDsl.*;

public class CatalogLoadSimulation extends Simulation {

    // Target application
    private final String baseUrl =
            System.getProperty("baseUrl", "http://localhost:8080");

    // Existing Catalog endpoint (can be overridden)
    private final String booksPath =
            System.getProperty("booksPath", "/books");

    private final String searchParameter =
            System.getProperty("searchParameter", "query");

    private final String searchTerm =
            System.getProperty("searchTerm", "");

    // HTTP configuration
    HttpProtocolBuilder httpProtocol = http
            .baseUrl(baseUrl)
            .acceptHeader("application/json");

    // Define one search request per virtual user
    ScenarioBuilder searchScenario =
            scenario("Catalog Book Search")
                    .exec(
                            http("Search Books")
                                    .get(booksPath)
                                    .queryParam(searchParameter, searchTerm)
                                    .check(status().is(200))
                    );

    // Inject 100 users over 20 seconds
    {
        setUp(
                searchScenario.injectOpen(
                        rampUsers(100).during(Duration.ofSeconds(20))
                )
        )
                .protocols(httpProtocol)
                .assertions(
                        global().failedRequests().count().is(0L)
                );
    }
}
