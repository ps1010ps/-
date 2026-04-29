package com.niuma.roaster.dto;

import javax.validation.constraints.NotBlank;

public class ReplyRequest {
    @NotBlank(message = "群名不能为空")
    private String groupName;

    @NotBlank(message = "发送者昵称不能为空")
    private String fromName;

    @NotBlank(message = "消息内容不能为空")
    private String text;

    public String getGroupName() { return groupName; }
    public void setGroupName(String groupName) { this.groupName = groupName; }

    public String getFromName() { return fromName; }
    public void setFromName(String fromName) { this.fromName = fromName; }

    public String getText() { return text; }
    public void setText(String text) { this.text = text; }

    private boolean isAtMe;
    public boolean isAtMe() { return isAtMe; }
    public void setAtMe(boolean atMe) { isAtMe = atMe; }
}