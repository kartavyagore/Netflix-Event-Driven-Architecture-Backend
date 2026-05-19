package com.neftlix.videoservice.controller;

import java.io.IOException;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.neftlix.videoservice.service.VideoService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@RestController
@RequestMapping("/api/v1/videos")
@Slf4j
@RequiredArgsConstructor
public class VideoController {

    private final VideoService videoService;
    

    //Upload video file to a movie
    //Accepts multipartfile
    //Return uploaded video url

    @PostMapping("/upload/{movieId}")
    public ResponseEntity<String> uploadVideo(@PathVariable String movieId, @RequestParam("file") MultipartFile file) throws IOException{
        log.info("Video uploaded request for movieId: "+movieId);
        log.info("file size in MB:"+ (file.getSize() / 1024 * 1024));

        if(file.isEmpty()){
            return ResponseEntity.badRequest().body("Empty file submitted");
        }

        String videoKey = videoService.uploadVideo(movieId, file);
        return ResponseEntity.ok(
            "file uploaded successfully to s3 and video key is : " + videoKey +
            "Encoding Started automatically in background via KAFKA"
        );
    }    
}
