# MyMusic Web Application

A Spring Boot web application that allows users to manage their music library with Google Drive integration. Users can download music from YouTube, organize songs into artists and playlists, and stream music directly from Google Drive.

## Features

- Google OAuth2 authentication
- Download music from YouTube with yt-dlp
- Organize music by artists and playlists
- Google Drive storage and streaming
- Responsive web interface with drag-and-drop support
- Music player with playback controls

## Prerequisites

- Java 23
- Maven 3.9+
- yt-dlp executable in the project root
- FFmpeg in the `ffmpeg/bin/` directory
- Google OAuth2 credentials

## Setup Instructions

1. Clone the repository:
   ```bash
   git clone <repository-url>
   cd mymusicweb
   ```

2. Set up Google OAuth2 credentials:
   - Go to Google Cloud Console
   - Create a new project or select existing one
   - Enable Google Drive API
   - Create OAuth2 credentials (Web application)
   - Add your redirect URIs (e.g., `http://localhost:8080/login/oauth2/code/google`)
   - Download the credentials file

3. Configure the application:
   - Copy your OAuth2 credentials to `application-local.yml`
   - Or set environment variables for `GOOGLE_CLIENT_ID` and `GOOGLE_CLIENT_SECRET`

4. Prepare external tools:
   - Download `yt-dlp.exe` and place it in the project root
   - Download FFmpeg and extract it to `ffmpeg/bin/` directory

5. Run the application:
   ```bash
   mvn spring-boot:run -Plocal
   ```

## Configuration

The application uses the following configuration hierarchy:

1. `application.yml` - Base configuration
2. `application-local.yml` - Local environment overrides (should contain sensitive data)

For production deployment, set the following environment variables:
- `GOOGLE_CLIENT_ID` - Your Google OAuth2 client ID
- `GOOGLE_CLIENT_SECRET` - Your Google OAuth2 client secret
- `SECURITY_REMEMBERME_KEY` - Remember me functionality key

## Security Notes

- OAuth2 credentials should never be committed to version control
- Use environment variables or external configuration files for sensitive data
- The remember me functionality uses a configurable key that should be unique and secure

## Architecture

- **Frontend**: Thymeleaf templates with Bootstrap and vanilla JavaScript
- **Backend**: Spring Boot with Spring Security and OAuth2
- **Storage**: Google Drive API for persistent storage
- **Caching**: In-memory caching for improved performance
- **Media Processing**: yt-dlp and FFmpeg for YouTube downloads and audio conversion