package com.neftlix.contentservice.dto;

import java.time.LocalDateTime;

import com.neftlix.contentservice.model.Genre;
import com.neftlix.contentservice.model.VideoStatus;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class MovieResponse {
    

    private String id;
    private String title;
    private String description;
    private int releaseYear;
    private double rating;
    private Genre genre;
    private String cast;
    private String director;
    private String thumbnailUrl;
    private int durationMinutes;
    private String videoKey;
    private String hlsUrl;
    private VideoStatus videoStatus;
    private LocalDateTime createdDate;

}
