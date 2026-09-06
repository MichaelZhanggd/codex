package com.example.agentdemo.chat;

public class UpstreamTimeoutException extends RuntimeException {

    public UpstreamTimeoutException() {
        super("Upstream AI service timed out");
    }
}
