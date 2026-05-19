package com.neftlix.streamingservice.service;

import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

import com.neftlix.streamingservice.event.VideoEncodedEvent;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
@RequiredArgsConstructor
public class VideoEncodedEventConsumer {

    private final RedisTemplate<String, String> redisTemplate;
    private final tools.jackson.databind.ObjectMapper objectMapper;

    private static final String MASTER_PLAYLIST_KEY_PREFIX = "streaming:playlist:";

    /**
     * Listens to video.encoded Kafka Topic.
     * Stores the master playlist key in Redis so the StreamingController can look it up.
     */
    @KafkaListener(topics = "video.encoded", groupId = "streaming-service-group")
    public void consumeVideoEncodedEvent(String message) {
        log.info("Received video.encoded event: {}", message);
        try {
            VideoEncodedEvent event = objectMapper.readValue(message, VideoEncodedEvent.class);

            if (event.isSuccess()) {
                String cacheKey = MASTER_PLAYLIST_KEY_PREFIX + event.getMovieId();
                redisTemplate.opsForValue().set(cacheKey, event.getMasterPlaylistKey());
                log.info("Master playlist key cached: {} for movie: {}", event.getMasterPlaylistKey(), event.getMovieId());
            } else {
                log.error("Encoding failed for movie: {} — {}", event.getMovieId(), event.getErrorMessage());
            }
        } catch (Exception e) {
            log.error("Failed to process video.encoded event: {}", e.getMessage(), e);
        }
    }
}
