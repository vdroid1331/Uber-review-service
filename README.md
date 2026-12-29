# Review service

Ratings and reviews: riders rate drivers, and drivers rate riders.

Part of a ride-hailing backend built from microservices. [uber-springboot-platform](https://github.com/vdroid1331/uber-springboot-platform) has the overview, the infrastructure and the scripts that start everything.

## API

Every call needs a token, which this service checks itself. Riders and drivers are identified by the token, never by an ID in the request.

| Path | Who |
|---|---|
| `POST /api/v1/reviews` | The rider and the driver of a completed ride, once each |
| `GET /api/v1/reviews` | Riders and drivers: what they wrote. `?bookingId=` for one ride |
| `GET /api/v1/reviews/received` | Riders and drivers: what others wrote about them |
| `POST /api/v1/reviews/{id}/report` | The person it is about, with a `reason` |
| `GET /api/v1/reviews/search` | Staff with `review:moderate`: all, reported or hidden ones |
| `PUT /api/v1/reviews/{id}/moderation` | Staff with `review:moderate`: hide it or keep it |
| `GET /api/v1/reviews/{id}` | The author, and staff with `review:moderate` |
| `PUT`, `DELETE /api/v1/reviews/{id}` | The author |

A review has a `rating` from 1 to 5 and optional `content`. A hidden review no longer counts. After each change the average of the rated person is calculated again and published as `rating.changed`, which the entity service copies into their profile.

API docs: `/swagger-ui.html` while it runs.

## Run

Java 25 and Docker are needed, and [UberSpringboot-Common](https://github.com/vdroid1331/UberSpringboot-Common) cloned next to this folder as `UberCommon`. It uses MySQL and Kafka.

```bash
./gradlew build
```

builds it and runs the tests, which start their own containers. To run it with everything else, use `scripts/start-all.sh` in the platform repo. It listens on port 7474.
