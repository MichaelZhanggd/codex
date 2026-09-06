package com.example.agentdemo.chat;

public record ChatEvent(String type, String content) {

    public static ChatEvent delta(String content) {
        return new ChatEvent("delta", content);
    }

    public static ChatEvent done() {
        return new ChatEvent("done", "");
    }
}
