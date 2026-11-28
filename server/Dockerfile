# Build from the repository root:  docker build -f server/Dockerfile -t lockin-server .
FROM golang:1.26-alpine AS build
WORKDIR /src
COPY server/go.mod server/go.sum ./
RUN go mod download
COPY server/*.go ./
RUN CGO_ENABLED=0 go build -trimpath -ldflags="-s -w" -o /lockin-server .

FROM alpine:3.22
RUN adduser -D -H -u 10001 lockin && mkdir /data /files && chown lockin /data
COPY --from=build /lockin-server /usr/local/bin/lockin-server
COPY web /app/web
USER lockin
VOLUME /data
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=3s CMD wget -qO- http://127.0.0.1:8080/api/health || exit 1
ENTRYPOINT ["lockin-server"]
