package com.neftlix.streamingservice.controller;

import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.CrossOrigin;

import com.neftlix.streamingservice.dto.StreamingResponse;
import com.neftlix.streamingservice.service.StreamingService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/stream")
@Slf4j
@CrossOrigin("*")
public class StreamingController {
    
    private final StreamingService streamingService;
    private final RedisTemplate<String,String> redisTemplate;

    private static final String MASTER_PLAYLIST_KEY_PREFIX = "streaming:playlist:";

    /**
     * Endpoints.
     */

    @GetMapping("/{movieId}")
    public ResponseEntity<StreamingResponse> getStreamingURL(@PathVariable String movieId){
        log.info("Streaming request received for movie: {}",movieId);
        
        String playListKey = redisTemplate.opsForValue().get(MASTER_PLAYLIST_KEY_PREFIX+movieId);

        if(playListKey == null || playListKey.isEmpty()){
            return ResponseEntity.notFound().build();
        }

        StreamingResponse streamingResponse = streamingService.getStreamingURL(movieId,playListKey);
        return ResponseEntity.ok(streamingResponse);
    }



    @GetMapping("/{movieId}/playlist")
    public ResponseEntity<String> getSignedPlaylist(
        @PathVariable String movieId,
        @RequestParam String path){
        
            String signedPlaylist = streamingService.getSignedPlaylist(movieId,path);
            return ResponseEntity.ok()
                .header("Content-Type","application/x-mpegURL")
                .body(signedPlaylist);
    }
}
