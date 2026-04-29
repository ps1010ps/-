package com.niuma.roaster.dto;

public class ReplyResponse {
    private String reply;

    public ReplyResponse() {}

    public ReplyResponse(String reply) {
        this.reply = reply;
    }

    public String getReply() { return reply; }
    public void setReply(String reply) { this.reply = reply; }
}