package com.neftlix.videoservice.service;

import java.io.IOException;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.neftlix.videoservice.event.VideoUploadedEvent;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

@Service
@Slf4j
@RequiredArgsConstructor
public class VideoService {


    private final S3Client s3Client;
    private final KafkaTemplate<String, VideoUploadedEvent> kafkaTemplate;

    @Value("${aws.s3.bucket-name}")
    private String bucketName;

    private static final String VIDEO_UPLOADED_TOPIC = "video.uploaded";

    

//Upload a video to AWS s3 and publish VideoUploadedEvent to Kafka
/**
 * 1. Receive Video
 * 2. Generate unique video key
 * 3. Upload video to S3
 * 4. Publish event to Kafka
 * 5. Return video key
 * 6. Encoding starts
 */
    
public String uploadVideo(String movieId, MultipartFile file) throws IOException {
    log.info("Starting video upload for a movie : " + movieId, file.getOriginalFilename());

    String videoKey = "raw/"+movieId+"/"+UUID.randomUUID()+"_"+file.getOriginalFilename();

    log.info("Generated video key : " + videoKey);

    

    //upload to S3
    PutObjectRequest putObjectRequest = PutObjectRequest.builder()
        .bucket(bucketName)
        .key(videoKey)
        .contentType(file.getContentType())
        .contentLength(file.getSize())
        .build();

    s3Client.putObject(putObjectRequest, RequestBody.fromInputStream(file.getInputStream(), file.getSize()));
    log.info("Video uploaded successfully to S3");

    //send kafka event Encoding service will consume this event and start encoding
    VideoUploadedEvent event = new VideoUploadedEvent(
        movieId,
        videoKey,
        bucketName,
        file.getOriginalFilename(),
        file.getSize()
    );

    log.info("Publishing video uploaded event to kafka");
    kafkaTemplate.send(VIDEO_UPLOADED_TOPIC, movieId,event);
    log.info("Event published successfully for movie id: "+ movieId);
    
    return videoKey;
}
}
