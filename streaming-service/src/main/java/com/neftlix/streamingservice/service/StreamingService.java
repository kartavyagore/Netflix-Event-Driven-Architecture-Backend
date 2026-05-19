package com.neftlix.streamingservice.service;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import com.neftlix.streamingservice.dto.StreamingResponse;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;

@Service
@Slf4j
@RequiredArgsConstructor
public class StreamingService {
    
    private final S3Client s3Client;
    private final S3Presigner s3Presigner;
    private final RedisTemplate<String,String> redisTemplate;

    @Value("${aws.s3.bucket-name}")
    private String bucketName;

    @Value("${aws.s3.presigned-url-expiry}")
    private long presignedUrlExpiry;

    private final static String STREAMING_URL_CACHE_PREFIX = "streaming:url:";


    public StreamingResponse getStreamingURL(String movieId, String playlistKey){

        String cahceKey = STREAMING_URL_CACHE_PREFIX + movieId;
        String cachedUrl = redisTemplate.opsForValue().get(cahceKey);

        if(cachedUrl !=null ){
            log.info("Serving playlist from cache for movie: {}",movieId);
            return new StreamingResponse(movieId,cachedUrl,"1080p,720p,480p,360p",presignedUrlExpiry);
        }

        //If cache is null then we need to generate the presigned url
        log.info("Generating presigned url for movie: {}",movieId);
        // Split playlist key for getting all the manifest files
        String presignedUrl = generatePresignedUrl(playlistKey);

        //cache in redis for 55 minutes only.
        redisTemplate.opsForValue().set(cahceKey, presignedUrl,55,TimeUnit.MINUTES);

        return new StreamingResponse(movieId,presignedUrl,"1080p,720p,480p,360p",presignedUrlExpiry);
    }


    private String generatePresignedUrl(String key){
        GetObjectRequest getObjectRequest = GetObjectRequest.builder()
            .bucket(bucketName)
            .key(key)
            .build();

        GetObjectPresignRequest presignRequest = GetObjectPresignRequest.builder()
            .signatureDuration(java.time.Duration.ofMinutes(presignedUrlExpiry))
            .getObjectRequest(getObjectRequest)
            .build();

        return s3Presigner.presignGetObject(presignRequest).url().toString();
    }

    /**
     * Invalidate cache streaming URL
     */

    public void invalidateStreamingURL(String movieId){
        log.info("Invalidating streaming URL for movie: {}",movieId);
        String cahceKey = STREAMING_URL_CACHE_PREFIX + movieId;
        redisTemplate.delete(cahceKey);
        log.info("Streaming URL for movie {} ",movieId);
    }

    //Key Method for generating signed playlist (Secured)
    public String getSignedPlaylist(String movieId, String playlistPath){
        //Get base path for this playlist
        String basePath = playlistPath.substring(0,playlistPath.lastIndexOf("/")+1);

        //Read m3u8 content from s3
        String m3u8Content = readFromS3(playlistPath);

        String signedContent = rewriteM3u8SignedUrl(basePath,m3u8Content);

        return signedContent;
    }

    private String rewriteM3u8SignedUrl(String basePath, String m3u8Content){
        StringBuilder rewritten = new StringBuilder();
        // Normalize CRLF → LF so trimmed checks work correctly
        String[] lines = m3u8Content.replace("\r\n", "\n").replace("\r", "\n").split("\n");

        for (String line : lines) {
            String trimmed = line.trim();

            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                rewritten.append(trimmed).append("\n");
                continue;
            }

            // FIX: ffmpeg generated a malformed line missing the '#' prefix. 
            // If we don't fix it, HLS.js treats it as a video chunk URL and crashes.
            if (trimmed.startsWith("EXT-XVERSION")) {
                rewritten.append("#").append(trimmed.replace("EXT-XVERSION", "EXT-X-VERSION")).append("\n");
                continue;
            }

            // Only sign lines that look like relative paths (no http scheme)
            if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                rewritten.append(trimmed).append("\n");
                continue;
            }

            // Only sign lines that are actual file paths (.m3u8 or .ts)
            if (trimmed.endsWith(".m3u8") || trimmed.endsWith(".ts")) {
                String fullKey = basePath + trimmed;
                String signedUrl = generatePresignedUrl(fullKey);
                rewritten.append(signedUrl).append("\n");
            } else {
                rewritten.append(trimmed).append("\n");
            }
        }
        return rewritten.toString();
    }

    //Read file content from S3
    private String readFromS3(String s3Key){
        GetObjectRequest getObjectRequest = GetObjectRequest.builder()
            .bucket(bucketName)
            .key(s3Key)
            .build();

        ResponseInputStream<GetObjectResponse> response = s3Client.getObject(getObjectRequest);

        return new BufferedReader(new InputStreamReader(response))
            .lines()
            .collect(Collectors.joining("\n"));
    }
    
}
