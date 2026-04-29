package com.niuma.roaster.controller;

import com.niuma.roaster.dto.ReplyRequest;
import com.niuma.roaster.dto.ReplyResponse;
import com.niuma.roaster.service.BotService;
import javax.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/bot")
public class BotController {

    private final BotService botService;

    public BotController(BotService botService) {
        this.botService = botService;
    }

    @PostMapping("/reply")
    public ReplyResponse reply(@Valid @RequestBody ReplyRequest request) {
        String reply = botService.generateReply(request);
        return new ReplyResponse(reply);
    }
}