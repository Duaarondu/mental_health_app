#!/usr/bin/env bash
# Runs a database change (.sql file) on the live Cloud SQL database (mindcare-db).
# No MySQL client or database password needed: it uses your gcloud login.
#
# Usage, from the mental_health_app folder:
#   bash database/migrations/run-on-cloud-sql.sh database/migrations/002_follow_up_messages.sql
#
# How it works: uploads the file to a private Cloud Storage bucket in the MindCare project,
# lets the Cloud SQL instance read it, then asks Cloud SQL to run it.
set -euo pipefail

FILE="${1:?Usage: bash database/migrations/run-on-cloud-sql.sh <file.sql>}"
PROJECT="${PROJECT:-project-9a708d40-8549-4e26-b1e}"
INSTANCE="${INSTANCE:-mindcare-db}"
DATABASE="${DATABASE:-mental_health_db}"
BUCKET="gs://${PROJECT}-sql-import"

if [ ! -f "$FILE" ]; then
  echo "No such file: $FILE (run this from the mental_health_app folder)"
  exit 1
fi

echo "Running $FILE on $INSTANCE ($DATABASE) in project $PROJECT"

# 1. A private bucket to hand the file to Cloud SQL (created once, reused after)
if ! gcloud storage buckets describe "$BUCKET" --project "$PROJECT" >/dev/null 2>&1; then
  echo "Creating bucket $BUCKET"
  gcloud storage buckets create "$BUCKET" --project "$PROJECT" --location us-east4
fi

# 2. Let the Cloud SQL instance read files in that bucket
SQL_ACCOUNT=$(gcloud sql instances describe "$INSTANCE" --project "$PROJECT" --format='value(serviceAccountEmailAddress)')
gcloud storage buckets add-iam-policy-binding "$BUCKET" --project "$PROJECT" \
  --member="serviceAccount:${SQL_ACCOUNT}" --role=roles/storage.objectViewer >/dev/null

# 3. Upload and run it
OBJECT="$BUCKET/$(date +%Y%m%d-%H%M%S)-$(basename "$FILE")"
gcloud storage cp "$FILE" "$OBJECT" --project "$PROJECT"
gcloud sql import sql "$INSTANCE" "$OBJECT" --database="$DATABASE" --project "$PROJECT" --quiet

echo "Done: $FILE ran on $INSTANCE."
