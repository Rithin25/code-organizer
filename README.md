# Code Organizer

## Run the complete stack with Docker Compose

The Compose stack contains the Spring Boot application, Oracle XE, Redis, and a
single-node Kafka broker. Oracle, Redis, Kafka, and uploaded profile pictures use
named volumes, so their data survives normal container recreation.

1. Create the local environment file:

   ```bash
   cp .env.example .env
   ```

2. Replace every `change-me` value in `.env`. The Google OAuth redirect URI must
   also be registered in Google Cloud Console.

3. If a standalone Oracle container is already using port `1521`, stop it before
   starting this stack:

   ```bash
   docker stop oracle-xe
   ```

4. Build and start all services:

   ```bash
   docker compose up --build
   ```

   This machine currently has the standalone Compose command, so use
   `docker-compose up --build` if `docker compose` is unavailable.

5. Open <http://localhost:8080>.

Useful commands:

```bash
docker compose ps
docker compose logs -f app
docker compose down
```

`docker compose down` keeps named-volume data. To deliberately delete all local
Compose data as well, run `docker compose down -v`.

From the host, Oracle is available at `localhost:1521/XEPDB1`, Redis at
`localhost:6379`, and Kafka at `localhost:9092`. Containers use their Compose
service names internally (`oracle`, `redis`, and `kafka`).

HTTP sessions, including Spring Security's authenticated user context and the
Google OAuth authorization request, are stored in Redis under the
`code-organizer:session` namespace. The browser receives a `SESSION` cookie that
contains only the Redis-backed session identifier. Local HTTP development keeps
the cookie's secure flag disabled; set `SESSION_COOKIE_SECURE=true` when the app
is served over HTTPS.

## Notification APIs

Notification APIs use the existing Google OAuth session and always resolve the
recipient from the authenticated user; callers cannot request another user's
notifications.

| Method | Endpoint | Purpose |
| --- | --- | --- |
| `GET` | `/api/notifications?page=0&size=20&unreadOnly=false` | List the current user's notifications, newest first |
| `GET` | `/api/notifications/unread-count` | Get the current user's unread count |
| `PATCH` | `/api/notifications/{id}/read` | Mark one owned notification as read |
| `PATCH` | `/api/notifications/read-all` | Mark the supplied, currently loaded notification IDs as read |

The two `PATCH` requests require the normal Spring Security CSRF token. Creation is intentionally an internal `NotificationService` operation rather than a
public endpoint. The Kafka notification consumer projects generic user activity
events into these notification records.

## Kafka user activity outbox

Comments, replies, and newly added upvotes write a structured user activity event to
`outbox_events` in the same Oracle transaction as the business change. A
scheduled publisher claims a small pending batch, publishes it to
`user-activity-events.v1`, and only then marks the row `PUBLISHED`. Each row is
claimed with an atomic status update, so multiple app instances cannot publish
the same pending row concurrently. Expired claims are recovered automatically.
Broker errors leave the row pending with exponential retry backoff.

The notification consumer projects each activity event into a notification and stores the outbox event ID in a
unique `notifications.source_event_id` column. This makes duplicate Kafka
delivery safe. Consumer failures are retried three times and then published to
`user-activity-events.v1.DLT` for investigation. Events use the target user ID as
the Kafka key, preserving per-recipient ordering.

Self-comments, self-replies, upvote removals, and self-upvotes do not create
notifications. Useful local checks:

```bash
docker compose exec kafka /opt/kafka/bin/kafka-topics.sh \
  --bootstrap-server localhost:19092 --list

docker compose exec oracle bash -lc 'sqlplus "$APP_USER/$APP_USER_PASSWORD@XEPDB1"'
```

Inside SQL*Plus:

```sql
SELECT status, COUNT(*) FROM outbox_events GROUP BY status;
SELECT id, attempts, last_error FROM outbox_events WHERE status = 'PENDING';
```
