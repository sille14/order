
package com.example.order.controller;

import com.example.order.model.Book;
import com.example.order.service.CatalogService;
import com.example.order.service.ShoppingCartService;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;

import java.util.NoSuchElementException;

@Controller
public class CartController {

    private final ShoppingCartService cartService;
    private final CatalogService catalogService;

    public CartController(
            ShoppingCartService cartService,
            CatalogService catalogService) {
        this.cartService = cartService;
        this.catalogService = catalogService;
    }

    @PostMapping("/cart/add")
    public String addToCart(
            @RequestParam long isbn,
            RedirectAttributes redirectAttributes) {

        try {
            Book book = catalogService.getBookByIsbn(isbn);
            cartService.addBook(book);

        } catch (ResourceAccessException |
                 HttpServerErrorException ex) {

            redirectAttributes.addFlashAttribute(
                    "cartError",
                    "Catalog is temporarily unavailable. " +
                            "The book was not added."
            );

        } catch (HttpClientErrorException.NotFound |
                 NoSuchElementException ex) {

            redirectAttributes.addFlashAttribute(
                    "cartError",
                    "The selected book could not be found."
            );
        }

        return "redirect:/cart";
    }

    @GetMapping("/cart")
    public String showCart(Model model) {

        model.addAttribute(
                "cart",
                cartService.getShoppingCart()
        );

        return "cart";
    }
}
