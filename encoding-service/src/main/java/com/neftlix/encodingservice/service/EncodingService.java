package com.neftlix.encodingservice.service;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import com.neftlix.encodingservice.event.VideoEncodedEvent;
import com.neftlix.encodingservice.event.VideoUploadedEvent;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

@Service
@Slf4j
@RequiredArgsConstructor
public class EncodingService {
    
    private final S3Client s3Client;
    private final KafkaTemplate<String, VideoEncodedEvent> kafkaTemplate;

    @Value("${aws.s3.bucket-name}")
    private String bucketName;

    @Value("${ffmpeg.path}")
    private String ffmpegPath;

    @Value("${encoding.base-path}")
    private String basePath;

    
    private static final String VIDEO_ENCODED_TOPIC="video.encoded";
    
    //videos qualities to encode
    // Format: resolution, bitrate ,height
    //higher bitrate = higher quality , lower bitrate = lower quality

    private static final List<int[]> VIDEO_QUALITIES= Arrays.asList(
        new int[] {1920, 5000, 1080}, // 1080p
        new int[] {1280, 2800, 720},  // 720p
        new int[] {854, 1200, 480},   // 480p
        new int[] {640, 800, 360}     // 360p
    );



    // Main Encoding pipeline
    /**
     * Step1: Download video from S3
     * Step2: Transcode video in multiple qualities using FFmpeg
     * Step3: Generate HLS Playlist (Master & Variant) for streaming
     * Step4: Upload encoded videos to S3
     * Step5: Publish video metadata to Kafka
     * Step6: Cleanup temporary files
     * @param event
     */
    public void encodeVideo(VideoUploadedEvent event){
        log.info("Received video encoding request for video: {}");
        
        //create a unique path for a movie
        String jobPath = basePath+"/"+event.getMovieId();

        try {
            //creating temp directories
            Files.createDirectories(Paths.get(jobPath));
            Files.createDirectories(Paths.get(jobPath+ "/encoded"));

            //step 1: Downloading raw video from S3
            String localVideoPath = jobPath+"/raw_video.mp4";
            downloadFromS3(event.getVideoKey(),localVideoPath);
            log.info("Raw Video downloaded to local video path : {}",localVideoPath);

            //step2: encode
            for(int[] qualities : VIDEO_QUALITIES){
                int width = qualities[0]; int bitrate = qualities[1]; int height = qualities[2];
                

                String qualityDir = jobPath+"/encoded/"+height+"p";
                Files.createDirectories(Paths.get(qualityDir));

                encodeToHLS(localVideoPath,qualityDir, width, height, bitrate);
                log.info("Encoded {}p successfully",height);

            }

            //Step 3 : generate master playlist
            String masterPlaylistPath = jobPath+"/encoded/master.m3u8";
            generateMasterPlaylist(masterPlaylistPath);
            log.info("Master playlist generated at : {}",masterPlaylistPath);

            //Step 4: Upload all back to s3
            String encodedPrefix = "encoded-videos/"+event.getMovieId()+"/";
            uploadEncodedFilesToS3(jobPath+"/encoded",encodedPrefix);
            log.info("All Encoded videos uploaded to s3 with prefix : {}",encodedPrefix);

            //Step5: Publish video metadata to Kafka

            String masterPlaylistKey = encodedPrefix+"master.m3u8";
            String hlsUrl = "https://"+bucketName+".s3.amazonaws.com/"+masterPlaylistKey;

            VideoEncodedEvent encodedEvent = new VideoEncodedEvent(
                event.getMovieId(),
                hlsUrl,
                masterPlaylistKey,
                true,
                null
            );

            kafkaTemplate.send(VIDEO_ENCODED_TOPIC,event.getMovieId(),encodedEvent);
            log.info("Video encoded event published to Kafka for MovieID: "+event.getMovieId());

            //Step 6: Cleanup
            // cleanup(jobPath);
            // log.info("Cleanup complete for job: {}",event.getMovieId());


        } catch (Exception e) {
            // TODO: handle exception
            log.error("Error during encoding failed movies: "+event.getMovieId(),e.getMessage());

            VideoEncodedEvent failureEvent = new VideoEncodedEvent(
                event.getMovieId(),
                null,
                null,
                false,
                e.getMessage()
            );
            kafkaTemplate.send(VIDEO_ENCODED_TOPIC,event.getMovieId(),failureEvent);
            log.info("Video encoded event published to Kafka for MovieID: "+event.getMovieId());

        }
        finally{
            cleanUpTempFiles(jobPath);
        }
    }

    private void cleanUpTempFiles(String jobPath){
        try {
            Path directoryPath = Paths.get(jobPath);
            if(Files.exists(directoryPath)){
                Files.walk(directoryPath).sorted(java.util.Comparator.reverseOrder()).map(Path::toFile).forEach(File::delete);
                log.info("Successfully cleaned up temporary files for job: {}",jobPath);
            }
        } catch (Exception e) {
            // TODO: handle exception
            log.error("Error cleaning up temp files for job: {}",jobPath,e);
        }
    }


    /**
     * Download video from S3
     * @param s3Key
     * @param localPath
     */
    private void downloadFromS3(String s3Key,String localPath){
        GetObjectRequest getObjectRequest = GetObjectRequest.builder()
        .bucket(bucketName)
        .key(s3Key)
        .build();

        s3Client.getObject(getObjectRequest,Paths.get(localPath));
        
    }

    private void encodeToHLS(String inputPath,String outputDir,int width,int height,int bitrate) throws IOException,InterruptedException {
        String playlistPath = outputDir+"/playlist.m3u8";

       String segmentPattern = outputDir+"/segment_%03d.ts";

       //FFMPEG command line Argument
       List<String> command = Arrays.asList(ffmpegPath,
       "-i",inputPath,
       "-vf","scale="+width+":"+height,
       "-c:v","libx264",
       "-b:v",bitrate+"k", //bitrate
       "-c:a","aac",
       "-b:a","128k",
       "-hls_time","10",
       "-hls_list_size","0",
       "-hls_segment_filename",segmentPattern,
       "-f","hls",
       playlistPath);
       
        ProcessBuilder processBuilder = new ProcessBuilder(command);
        processBuilder.redirectErrorStream(true);
        Process process = processBuilder.start();
        int exitCode = process.waitFor();
        if(exitCode != 0){
            throw new RuntimeException("FFMPEG encoding failed with exit code "+exitCode);
        }
        log.info("Successfully encoded {}p video",height);
    }

    private void generateMasterPlaylist(String masterPlaylistPath) throws IOException{
        StringBuilder master = new StringBuilder();
        master.append("#EXTM3U\n");
        master.append("EXT-XVERSION:3\n\n");

        int[][] qualities = {{1920, 5000, 1080}, {1280, 2800, 720}, {854, 1200, 480}, {640, 800, 360}};

        for(int[] q : qualities){
            int width = q[0];
            int bitrate = q[1];
            int height = q[2];

            master.append("#EXT-XSTREAM-INF:BANDWIDTH=").append(bitrate*1000).append(", RESOLUTION=")
            .append(width).append("x").append(height).append(",CODECS=\"avc1.42e01e,mp4a.40.2\"\n").append(height).append("p/playlist.m3u8\n\n");
        }

        //write the final master playlist to file 
        Files.writeString(Paths.get(masterPlaylistPath),master.toString());
        log.info("Master playlist generated at: {}",masterPlaylistPath);
    }

    
    private void uploadEncodedFilesToS3(String localDir,String s3Prefix) throws IOException {
        File directory = new File(localDir);
        uploadDirectoryToS3(directory,localDir,s3Prefix);
    }

    
    private void uploadDirectoryToS3(File directory,String baseDir,String s3Prefix) throws IOException {
       
        for(File file : directory.listFiles()){
            if(file.isDirectory()){
                uploadDirectoryToS3(file,baseDir,s3Prefix);
            }else{
                String relativePath = file.getAbsolutePath().substring(baseDir.length()+1).replace("\\","/");
                String s3Key = s3Prefix + relativePath;
            

                String contentType = file.getName().endsWith(".m3u8") ? "application/x-mpegURL" : "video/MP2T";

                PutObjectRequest putObjectRequest = PutObjectRequest.builder()
                .bucket(bucketName)
                .key(s3Key)
                .contentType(contentType)
                .build();

                s3Client.putObject(putObjectRequest,RequestBody.fromFile(file));
                log.info("Uploaded file to S3: {}",s3Key);
            }
            
        }
    }
}
