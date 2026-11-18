package com.github.finncull.urlshortener.repository;

import com.github.finncull.urlshortener.model.Link;
import org.springframework.data.repository.CrudRepository;

public interface LinkRepository extends CrudRepository<Link, String> {
}
