# Setup Guide for MyMusic Web Application

This guide will walk you through setting up the MyMusic Web Application with Google OAuth2 authentication.

## Prerequisites

- Java 23 installed
- Maven 3.9+ installed
- Git installed (optional, for cloning the repository)

## Step 1: Clone and Prepare the Repository

1. Clone the repository:
   ```bash
   git clone <repository-url>
   cd WebMyMusicStorage
   ```

2. Create the required directory structure for external tools:
   ```bash
   mkdir ffmpeg
   mkdir ffmpeg/bin
   ```

## Step 2: Set Up External Tools

1. Download `yt-dlp.exe` from https://github.com/yt-dlp/yt-dlp/releases and place it in the project root directory.

2. Download FFmpeg from https://ffmpeg.org/download.html and extract the contents of the `bin` folder to `ffmpeg/bin/` in your project root.

## Step 3: Configure Google OAuth2

1. Go to the [Google Cloud Console](https://console.cloud.google.com/).

2. Create a new project or select an existing one.

3. Navigate to "APIs & Services" > "Credentials".

4. Click "Create Credentials" > "OAuth 2.0 Client IDs".

5. Configure the consent screen if prompted:
   - Select "External" for user type
   - Fill in the required application information
   - Add the following scopes:
     - `.../auth/userinfo.email`
     - `.../auth/userinfo.profile`
     - `openid`
     - `https://www.googleapis.com/auth/drive`

6. Create OAuth 2.0 Client ID:
   - Application type: Web application
   - Authorized redirect URIs: Add `http://localhost:8080/login/oauth2/code/google`
   - Note down the Client ID and Client Secret

## Step 4: Configure Application Settings

1. Create a local configuration file `application-local.yml` in the project root:
   ```yaml
   spring:
     security:
       oauth2:
         client:
           registration:
             google:
               client-id: YOUR_GOOGLE_CLIENT_ID
               client-secret: YOUR_GOOGLE_CLIENT_SECRET
               scope:
                 - openid
                 - profile
                 - email
                 - https://www.googleapis.com/auth/drive
   ```

2. Replace `YOUR_GOOGLE_CLIENT_ID` and `YOUR_GOOGLE_CLIENT_SECRET` with the values from Step 3.

## Step 5: Run the Application

1. Make sure you have all required dependencies installed.

2. Run the application using Maven:
   ```bash
   mvn spring-boot:run -Plocal
   ```

3. Alternatively, you can use the provided script:
   - On Windows: `run-app.bat`
   - On Unix/Linux: `chmod +x run-app.sh && ./run-app.sh`

4. Open your browser and navigate to `http://localhost:8080`.

## Troubleshooting

### Common Issues

1. **Application won't start**:
   - Ensure Java 23 is installed and in your PATH
   - Ensure Maven is installed and in your PATH
   - Verify that `yt-dlp.exe` is in the project root
   - Verify that FFmpeg binaries are in `ffmpeg/bin/`

2. **OAuth2 authentication fails**:
   - Verify that the redirect URI in Google Cloud Console matches exactly `http://localhost:8080/login/oauth2/code/google`
   - Ensure the client ID and secret are correctly configured
   - Check that the required OAuth scopes are enabled

3. **Download from YouTube fails**:
   - Ensure `yt-dlp.exe` is executable and in the project root
   - Ensure FFmpeg is properly installed in `ffmpeg/bin/`
   - Check that the application has write permissions to the `temp_downloads/` directory

4. **Google Drive integration issues**:
   - Verify that the Google Drive API is enabled in the Google Cloud Console
   - Ensure the OAuth2 scope `https://www.googleapis.com/auth/drive` is granted

### Environment Variables (Alternative Configuration)

Instead of using `application-local.yml`, you can set the following environment variables:

- `GOOGLE_CLIENT_ID` - Your Google OAuth2 client ID
- `GOOGLE_CLIENT_SECRET` - Your Google OAuth2 client secret
- `SECURITY_REMEMBERME_KEY` - Key for remember me functionality

## Security Best Practices

- Never commit OAuth2 credentials to version control
- Use environment variables in production environments
- Regularly rotate your OAuth2 credentials
- Monitor your Google Cloud Console for unusual API usage
- Ensure HTTPS is used in production deployments

## Updating the Application

To update to the latest version:

1. Pull the latest changes: `git pull origin main`
2. Update dependencies: `mvn clean install`
3. Restart the application