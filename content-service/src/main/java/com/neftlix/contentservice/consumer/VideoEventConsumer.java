package com.neftlix.contentservice.consumer;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.neftlix.contentservice.event.VideoEncodedEvent;
import com.neftlix.contentservice.event.VideoUploadedEvent;
import com.neftlix.contentservice.service.MovieService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
@RequiredArgsConstructor
public class VideoEventConsumer {

    private final MovieService movieService;
    private final ObjectMapper objectMapper;

    /**
     * Listens to video.uploaded topic (published by video-service).
     * Updates the movie's videoKey and sets its status to UPLOADED.
     */
    @KafkaListener(topics = "video.uploaded", groupId = "content-service-group")
    public void onVideoUploaded(String message) {
        log.info("Received video.uploaded event: {}", message);
        try {
            VideoUploadedEvent event = objectMapper.readValue(message, VideoUploadedEvent.class);
            movieService.updateVideoKey(event.getMovieId(), event.getVideoKey());
            log.info("VideoKey updated for movieId: {}", event.getMovieId());
        } catch (Exception e) {
            log.error("Failed to process video.uploaded event: {}", e.getMessage(), e);
        }
    }

    /**
     * Listens to video.encoded topic (published by encoding-service).
     * Updates the movie's hlsUrl and sets its status to READY.
     */
    @KafkaListener(topics = "video.encoded", groupId = "content-service-group")
    public void onVideoEncoded(String message) {
        log.info("Received video.encoded event: {}", message);
        try {
            VideoEncodedEvent event = objectMapper.readValue(message, VideoEncodedEvent.class);
            if (!event.isSuccess()) {
                log.warn("Encoding failed for movieId: {} — {}", event.getMovieId(), event.getErrorMessage());
                return;
            }
            movieService.updateHlsUrl(event.getMovieId(), event.getHlsUrl());
            log.info("HLS URL updated for movieId: {}", event.getMovieId());
        } catch (Exception e) {
            log.error("Failed to process video.encoded event: {}", e.getMessage(), e);
        }
    }
}
