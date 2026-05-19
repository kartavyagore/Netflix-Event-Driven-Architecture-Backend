package com.neftlix.contentservice.service;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.neftlix.contentservice.dto.MovieRequest;
import com.neftlix.contentservice.dto.MovieResponse;
import com.neftlix.contentservice.model.Genre;
import com.neftlix.contentservice.model.Movie;
import com.neftlix.contentservice.model.VideoStatus;
import com.neftlix.contentservice.repository.MovieRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
@RequiredArgsConstructor
public class MovieService {

    private final MovieRepository movieRepository;


    public MovieResponse addMovie(MovieRequest movieRequest){
        log.info("Adding new movie to database");
        Movie movie = Movie.builder()
            .title(movieRequest.getTitle())
            .genre(movieRequest.getGenre())
            .releaseYear(movieRequest.getReleaseYear())
            .description(movieRequest.getDescription())
            .durationMinutes(movieRequest.getDurationMinutes())
            .rating(movieRequest.getRating())
            .cast(movieRequest.getCast())
            .director(movieRequest.getDirector())
            .thumbnailUrl(movieRequest.getThumbnailUrl())
            .videoStatus(VideoStatus.PENDING)
            .build();

            Movie savedMovie = movieRepository.save(movie);
            log.info("Movie added in the database successfully" + savedMovie.getId());
            return mapToResponse(savedMovie);

    }

    private MovieResponse mapToResponse(Movie movie){
        return MovieResponse.builder()
            .id(movie.getId())
            .title(movie.getTitle())
            .genre(movie.getGenre())
            .releaseYear(movie.getReleaseYear())
            .description(movie.getDescription())
            .durationMinutes(movie.getDurationMinutes())
            .rating(movie.getRating())
            .cast(movie.getCast())
            .director(movie.getDirector())
            .thumbnailUrl(movie.getThumbnailUrl())
            .videoKey(movie.getVideoKey())
            .hlsUrl(movie.getHlsUrl())
            .videoStatus(movie.getVideoStatus())
            .createdDate(movie.getCreatedDate())
            .build();
    }
    public List<MovieResponse> getAllMovies(){
        log.info("Fetching all the movies from the db");
        return movieRepository.findAll().stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    public MovieResponse getMoviesById(String movieId){
        log.info("fetching movie with this id: "+movieId);
        Movie movie = movieRepository.findById(movieId).orElseThrow(() -> new RuntimeException("Movie not found"));
        return mapToResponse(movie);
    }
    public List<MovieResponse> searchMovies(String title){
        log.info("Fetching movies with title: " + title);
        return movieRepository.findByTitleContainingIgnoreCase(title).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    public List<MovieResponse> getMoviesByGenre(Genre genre){
        log.info("Fetching movies by genre: " + genre);
        return movieRepository.findByGenre(genre).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    public void updateVideoKey(String movieId, String videoKey){
        log.info("Updating video key for movie: " + movieId);
        Movie movie = movieRepository.findById(movieId).orElseThrow(() -> new RuntimeException("Movie not found"+movieId));
        movie.setVideoKey(videoKey);
        movie.setVideoStatus(VideoStatus.UPLOADED);
        movieRepository.save(movie);
        log.info("Video key updated successfully");
    }

    public void updateHlsUrl(String movieId, String hlsUrl){
        log.info("Updating hls url for movie: " + movieId);
        Movie movie = movieRepository.findById(movieId).orElseThrow(() -> new RuntimeException("Movie not found"+movieId));
        movie.setHlsUrl(hlsUrl);
        movie.setVideoStatus(VideoStatus.READY);
        movieRepository.save(movie);
        log.info("Movie is now ready for the straming. Hls url: "+hlsUrl);
    }

}
