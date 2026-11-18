package com.github.finncull.urlshortener.controller;

import com.github.finncull.urlshortener.dto.CreateLinkRequest;
import com.github.finncull.urlshortener.dto.LinkResponse;
import com.github.finncull.urlshortener.model.Link;
import com.github.finncull.urlshortener.service.LinkService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@RestController
public class LinkController {

    private final LinkService service;
    private final String baseUrl;

    public LinkController(LinkService service, @Value("${app.base-url}") String baseUrl){
        this.service = service;
        this.baseUrl = baseUrl;
    }

    @GetMapping("/{shortCode}")
    public ResponseEntity<Void> redirect(@PathVariable String shortCode){
        String url = service.resolveOriginalUrl(shortCode);
        return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(url)).build();
    }

    @GetMapping("/api/links/{shortCode}")
    public ResponseEntity<LinkResponse> getLink(@PathVariable String shortCode){
        return ResponseEntity.ok(toResponse(service.findLink(shortCode)));
    }

    @PostMapping("/api/links")
    public ResponseEntity<LinkResponse> createLink(@Valid @RequestBody CreateLinkRequest request){
        Link link = service.createLink(request.originalUrl(), request.expiryDate());
        // Location identifies the created API resource; the short URL people share is in the body.
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{shortCode}")
                .buildAndExpand(link.getShortCode())
                .toUri();
        return ResponseEntity.created(location).body(toResponse(link));
    }

    private LinkResponse toResponse(Link link){
        return new LinkResponse(
                link.getShortCode(),
                baseUrl + link.getShortCode(),
                link.getOriginalUrl(),
                link.getExpiryDate());
    }
}
