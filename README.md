# Netflix Clone - EDA Microservices Backend

This repository contains the backend microservices for a Netflix-like streaming platform. Built with **Spring Boot**, **Kafka**, **Redis**, and **AWS S3**, it implements a scalable, event-driven architecture to handle video uploading, asynchronous encoding, content metadata management, and secure streaming.

## 🏗️ Architecture Flowchart

```mermaid
graph TD
    Client[Web Client]

    subgraph "Microservices (Spring Boot)"
        VS[Video Service<br/>:8085]
        ES[Encoding Service<br/>:8082]
        CS[Content Service<br/>:8081]
        SS[Streaming Service<br/>:8084]
    end

    subgraph "Infrastructure"
        Kafka[Apache Kafka<br/>:9092]
        Redis[Redis Cache<br/>:6379]
        MySQL[(MySQL DB<br/>:3306)]
        S3[(AWS S3 Bucket)]
    end

    Client -- "1. Upload Video" --> VS
    VS -- "2. Upload Raw Video" --> S3
    VS -- "3. Publish 'VideoUploaded'" --> Kafka

    Kafka -- "4. Consume Event" --> ES
    ES -- "5. Download & Encode (FFmpeg)" --> S3
    ES -- "6. Publish 'EncodingComplete'" --> Kafka

    Kafka -- "7. Consume Metadata" --> CS
    CS -- "8. Save Video Details" --> MySQL

    Client -- "9. Request Stream URL" --> SS
    SS -- "10. Check Cache" --> Redis
    SS -- "11. Generate Presigned URL" --> S3
    S3 -- "12. Stream Video Content" --> Client
```

## 🚀 Services Overview

### 1. Video Service (`video-service`)
- **Port:** `8085`
- **Responsibility:** Handles raw video uploads (supports multipart files up to 2GB).
- **Flow:** Receives the video file, uploads it to an AWS S3 bucket, and publishes a `VideoUploadedEvent` message to a Kafka topic for further processing.

### 2. Encoding Service (`encoding-service`)
- **Port:** `8082`
- **Responsibility:** Asynchronous video processing and encoding.
- **Flow:** Consumes the uploaded video event from Kafka, downloads the raw file from S3, uses FFmpeg to encode the video (into HLS format or multiple resolutions), uploads the encoded segments back to S3, and publishes an event that encoding is complete.

### 3. Content Service (`content-service`)
- **Port:** `8081`
- **Responsibility:** Manages the movie/video catalog and metadata.
- **Flow:** Connects to MySQL (`content_db`) via Spring Data JPA. Listens to Kafka events to update the catalog when new videos are successfully encoded and ready to stream.

### 4. Streaming Service (`streaming-service`)
- **Port:** `8084`
- **Responsibility:** Serves video playback securely to the web player.
- **Flow:** Interacts with Redis to cache streaming URLs. Connects to AWS S3 to generate temporary pre-signed URLs (e.g., 60s expiry) for secure video streaming directly to the client.

## 🛠️ Technology Stack
- **Framework:** Spring Boot 3.x, Spring Cloud
- **Event Streaming:** Apache Kafka & Zookeeper
- **Database:** MySQL 8.0 (Spring Data JPA)
- **Caching:** Redis
- **Storage:** AWS S3
- **Video Processing:** FFmpeg
- **Build Tool:** Maven

## ⚙️ Running Locally

### Prerequisites
- JDK 17+
- Maven
- Docker & Docker Compose
- FFmpeg installed locally (`/opt/homebrew/bin/ffmpeg` on macOS)
- Local MySQL instance running on port 3306 with a database named `content_db`

### 1. Start Infrastructure
Run the `docker-compose.yml` to spin up Kafka, Zookeeper, and Redis.
```bash
docker-compose up -d
```

### 2. Configure Environment Variables
Update the `application.yaml` for each service with your AWS Credentials, or export them in your terminal:
```yaml
aws:
  access-key: YOUR_ACCESS_KEY
  secret-key: YOUR_SECRET_KEY
```

### 3. Start the Services
Navigate to each service directory and start them using Maven wrapper:
```bash
cd video-service && ./mvnw spring-boot:run
cd encoding-service && ./mvnw spring-boot:run
cd content-service && ./mvnw spring-boot:run
cd streaming-service && ./mvnw spring-boot:run
```

## 📄 License
This project is licensed under the MIT License.
