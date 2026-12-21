--liquibase formatted sql

--changeset zforgo:cdc-monitoring-outbox-publication dbms:postgresql
--preconditions onFail:MARK_RAN
--precondition-sql-check expectedResult:0 SELECT count(*) FROM pg_publication WHERE pubname = 'device_monitoring_outbox_pub'
CREATE PUBLICATION device_monitoring_outbox_pub FOR TABLE public.device_monitoring_outbox
