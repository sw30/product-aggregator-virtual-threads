package com.example.aggregator.service;

public class UpstreamTimeoutException extends RuntimeException {
    public UpstreamTimeoutException(String msg) {
        super(msg);
    }
}
