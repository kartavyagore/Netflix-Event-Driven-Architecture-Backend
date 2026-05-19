package com.neftlix.contentservice.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.neftlix.contentservice.dto.MovieRequest;
import com.neftlix.contentservice.dto.MovieResponse;
import com.neftlix.contentservice.model.Genre;
import com.neftlix.contentservice.service.MovieService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;


@RestController
@RequestMapping("/api/v1/movies")
@Slf4j
@RequiredArgsConstructor
public class ContentController {
    private final MovieService movieService;

    @PostMapping
    public ResponseEntity<MovieResponse> uploadMovie(
        @Valid @RequestBody MovieRequest movieRequest) {
        return ResponseEntity.status(HttpStatus.CREATED).body(movieService.addMovie(movieRequest));
    }


    @GetMapping
    public ResponseEntity<List<MovieResponse>> getAllMovies() {
        return ResponseEntity.status(HttpStatus.OK).body(movieService.getAllMovies());
    }
    
    @GetMapping("/genre/{genre}")
    public ResponseEntity<List<MovieResponse>> getMoviesByGenre(@PathVariable Genre genre){
        return ResponseEntity.ok(movieService.getMoviesByGenre(genre));
    }


    @GetMapping("/{movieId}")
    public ResponseEntity<MovieResponse> getMoviesById(@PathVariable String movieId){
        return ResponseEntity.ok(movieService.getMoviesById(movieId));
    }

    @GetMapping("/search")
    public ResponseEntity<List<MovieResponse>> searchmovies(@RequestParam String title){
        return ResponseEntity.ok(movieService.searchMovies(title));
    }

}
