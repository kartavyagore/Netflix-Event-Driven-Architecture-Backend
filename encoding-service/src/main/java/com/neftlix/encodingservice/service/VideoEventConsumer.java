package com.neftlix.encodingservice.service;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

import com.neftlix.encodingservice.event.VideoUploadedEvent;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
@RequiredArgsConstructor
public class VideoEventConsumer {

    private final EncodingService encodingService;
    
    /**
     * It listens to the video upload events from the bucket
     * FLOW: Video Service -> s3 upload -> Kafka(video.uploaded) -> Encoding Service ->
     * ffmpeg -> s3 new bucket -> DB update
     * @param event
     */
    
    @KafkaListener(topics = "video.uploaded",groupId = "encoding-service-group")
    public void consumeVideoUploadEvent(VideoUploadedEvent event){
        log.info("Received video upload event: {}",event.getMovieId());
        try {
            encodingService.encodeVideo(event);
        } catch (Exception e) {
            log.error("Error encoding video: "+event.getMovieId()+" Error: "+e.getMessage());
        }
    }
    
}
