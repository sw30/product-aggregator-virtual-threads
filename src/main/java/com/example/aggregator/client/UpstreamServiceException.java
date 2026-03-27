package com.example.aggregator.client;

public class UpstreamServiceException extends RuntimeException {
    public UpstreamServiceException(String msg) {
        super(msg);
    }
}
