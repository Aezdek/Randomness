FROM golang:1.24-alpine AS build
WORKDIR /src
COPY go.mod go.sum ./
RUN go mod download
COPY . .
RUN CGO_ENABLED=0 go build -trimpath -ldflags="-s -w" -o /famloc-server ./cmd/famloc-server

FROM gcr.io/distroless/static-debian12:nonroot
COPY --from=build /famloc-server /famloc-server
ENV FAMLOC_DATA=/data
VOLUME /data
EXPOSE 8080
ENTRYPOINT ["/famloc-server"]
CMD ["serve"]
