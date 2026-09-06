package com.example.agentdemo.chat;

public class UpstreamServiceException extends RuntimeException {

    public UpstreamServiceException(int statusCode) {
        super("Upstream AI service returned HTTP " + statusCode);
    }
}
