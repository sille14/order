
package com.example.order.service;

import com.example.order.model.Book;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.resilience.annotation.EnableResilientMethods;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestClient;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

@SpringJUnitConfig(CatalogServiceRetryTest.TestConfig.class)
class CatalogServiceRetryTest {

    @Autowired
    private CatalogService catalogService;

    @Autowired
    private TestFixture fixture;

    // The RestClient.Builder must be connected to
    // MockRestServiceServer before CatalogService builds it.
    record TestFixture(
            RestClient.Builder builder,
            MockRestServiceServer server) {
    }

    @Configuration
    @EnableResilientMethods
    static class TestConfig {

        @Bean
        TestFixture testFixture() {
            RestClient.Builder builder = RestClient.builder();

            MockRestServiceServer server =
                    MockRestServiceServer.bindTo(builder).build();

            return new TestFixture(builder, server);
        }

        @Bean
        CatalogService catalogService(TestFixture fixture) {
            return new CatalogService(
                    fixture.builder(),
                    "http://localhost:8080"
            );
        }
    }

    @BeforeEach
    void setUp() {
        fixture.server().reset();
    }

    @AfterEach
    void verifyRequests() {
        fixture.server().verify();
    }

    @Test
    void retriesAndEventuallySucceeds() {

        String url = "http://localhost:8080/books?query=Java";

        // Attempt 1: server error
        fixture.server()
                .expect(requestTo(url))
                .andRespond(withServerError());

        // Attempt 2: server error
        fixture.server()
                .expect(requestTo(url))
                .andRespond(withServerError());

        // Attempt 3: success
        String response = """
                [
                    {
                        "isbn": 9780132350884,
                        "title": "Clean Code",
                        "author": "Robert C. Martin",
                        "description": "Software craftsmanship"
                    }
                ]
                """;

        fixture.server()
                .expect(requestTo(url))
                .andRespond(withSuccess(
                        response,
                        MediaType.APPLICATION_JSON
                ));

        List<Book> books = catalogService.searchBooks("Java");

        assertEquals(1, books.size());
        assertEquals("Clean Code", books.get(0).getTitle());
    }

    @Test
    void stopsAfterAllRetriesFail() {

        String url = "http://localhost:8080/books?query=Java";

        // Exactly three failed HTTP requests
        for (int i = 0; i < 3; i++) {
            fixture.server()
                    .expect(requestTo(url))
                    .andRespond(withServerError());
        }

        assertThrows(
                HttpServerErrorException.class,
                () -> catalogService.searchBooks("Java")
        );
    }

    @Test
    void doesNotRetryOn404() {

        String url =
                "http://localhost:8080/books/9780132350884";

        // Expect only one HTTP request
        fixture.server()
                .expect(requestTo(url))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));

        assertThrows(
                HttpClientErrorException.NotFound.class,
                () -> catalogService.getBookByIsbn(9780132350884L)
        );
    }
}
