# Google Drive Database Backup Setup

This guide explains how to set up automatic daily backups of your SQLite database to Google Drive using Google Cloud Storage.

## Overview

The Database.java file now includes automatic daily backup functionality that:
- Checks once per day at midnight if the database file has been modified
- If changes are detected, uploads a timestamped backup to Google Cloud Storage
- Stores backups with the naming convention: `pvandy_backup_YYYY-MM-DD_HH-mm-ss.db`

## Setup Instructions

### 1. Create a Google Cloud Project

1. Go to [Google Cloud Console](https://console.cloud.google.com)
2. Create a new project (or use an existing one)
3. Enable the "Cloud Storage API"

### 2. Create a Service Account

1. In the Google Cloud Console, go to **Service Accounts** (under IAM & Admin)
2. Click **Create Service Account**
3. Fill in the service account name (e.g., "pvandy-backup")
4. Click **Create and Continue**
5. Grant the service account the **Storage Admin** role
6. Click **Continue** and then **Done**

### 3. Create and Download Service Account Key

1. Click on the newly created service account
2. Go to the **Keys** tab
3. Click **Add Key** → **Create new key**
4. Choose **JSON** format
5. Click **Create** - this will download a JSON file

### 4. Create Google Cloud Storage Bucket

1. In the Google Cloud Console, go to **Cloud Storage** → **Buckets**
2. Click **Create** to create a new bucket
3. Name the bucket (must be globally unique, e.g., `pvandy-backups-{your-name}`)
4. Choose your preferred location and storage class
5. Click **Create**

### 5. Place Credentials in Your Project

1. Take the JSON file downloaded from step 3
2. Rename it to `credentials.json`
3. Place it in the root directory of your project (same level as `pom.xml`)

**Important**: Add `credentials.json` to your `.gitignore` to avoid committing credentials:

```
echo "credentials.json" >> .gitignore
```

### 6. Update Bucket Name (if needed)

In `Database.java`, update the `GOOGLE_DRIVE_BACKUP_FOLDER` constant if your bucket name is different:

```java
private static final String GOOGLE_DRIVE_BACKUP_FOLDER = "your-bucket-name";
```

### 7. Build and Run

```bash
mvn clean install
mvn spring-boot:run
```

## How It Works

1. When the application starts, `initializeDb()` is called
2. Google Cloud Storage credentials are loaded from `credentials.json`
3. A scheduled task is started that runs daily at midnight
4. Each day at midnight, the system checks if the database file has been modified
5. If changes are detected, a backup is uploaded to Google Cloud Storage with a timestamp

## Monitoring

You'll see log messages like:

```
Google Cloud Storage initialized successfully for backups.
Daily database backup scheduler started. Next backup check in 12 hours.
Database has been modified. Backing up to Google Drive...
Database backup successfully uploaded to Google Drive: pvandy_backup_2024-01-18_14-30-45.db
```

Or if the database hasn't changed:

```
Database has not been modified since last backup. Skipping backup.
```

## Troubleshooting

### Credentials not found
If you see: "Google Cloud credentials not found. Database backups to Google Drive will be disabled."
- Ensure `credentials.json` is in the root directory of your project
- Verify the JSON file contains valid service account credentials

### Permission denied errors
- Ensure the service account has the **Storage Admin** role assigned
- Verify the bucket exists and the bucket name matches `GOOGLE_DRIVE_BACKUP_FOLDER`

### Backups not uploading
- Check that Google Cloud Storage is initialized (look for the success message in logs)
- Verify your internet connection
- Check that the database file path is correct (JDBC_URL_DEV or JDBC_URL_PROD)

## Storage Considerations

- Each backup is a full copy of your SQLite database
- Google Cloud Storage billing applies based on storage size and operations
- Consider implementing a cleanup/retention policy for old backups after several months

For more info on Google Cloud Storage pricing, visit: https://cloud.google.com/storage/pricing
