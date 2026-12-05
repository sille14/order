package com.example.order.controller;

import com.example.order.model.Book;
import com.example.order.service.CatalogService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;

import java.util.List;

@Controller
public class CatalogController {

    private final CatalogService catalogService;

    public CatalogController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping("/catalog")
    public String showCatalog(
            @RequestParam(defaultValue = "") String query,
            Model model) {

        List<Book> books = List.of();
        boolean catalogUnavailable = false;

        if(!query.isBlank()) {
            try {
                books = catalogService.searchBooks(query);
            } catch (ResourceAccessException | HttpServerErrorException ex) {

                catalogUnavailable = true;
            }
        }

        model.addAttribute("books", books);
        model.addAttribute("query", query);
        model.addAttribute("catalogUnavailable", catalogUnavailable);

        return "catalog";
    }

    @GetMapping("/")
    public String home() {
        return "redirect:/catalog";
    }

}
