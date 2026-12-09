FROM alpine:3.24
RUN apk add --no-cache tcpdump logrotate tzdata
COPY --chmod=0755 ./entrypoint.sh /etc/device-simulator/bin/entrypoint.sh
COPY --chmod=0644 icmp-ping.logrotate /etc/logrotate.d/icmp-ping
RUN echo '0 0 * * * /usr/sbin/logrotate -s /var/log/icmp/logrotate.status /etc/logrotate.d/icmp-ping' \
      > /etc/crontabs/root
ENV TZ=Europe/Budapest
ENTRYPOINT ["/etc/device-simulator/bin/entrypoint.sh"]
