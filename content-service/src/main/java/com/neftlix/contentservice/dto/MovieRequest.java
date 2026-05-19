package com.neftlix.contentservice.dto;

import com.neftlix.contentservice.model.Genre;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class MovieRequest {

    @NotBlank(message = "Title is required")
    private String title;
    private String description;
    private int releaseYear;
    private double rating;

    @NotNull(message = "Genre is required")
    private Genre genre;
    private String cast;
    private String director;
    private String thumbnailUrl;
    private int durationMinutes;

}
