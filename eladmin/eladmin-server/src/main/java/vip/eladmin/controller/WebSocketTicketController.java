package vip.eladmin.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vip.eladmin.common.api.WebSocketAuthApi;
import vip.eladmin.system.auth.token.TokenProvider;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Collections;
import java.util.Map;

@RestController
@RequiredArgsConstructor
public class WebSocketTicketController {

    private final WebSocketAuthApi webSocketAuthApi;
    private final TokenProvider tokenProvider;

    @PostMapping("/auth/websocket-ticket")
    public ResponseEntity<Map<String, String>> issueTicket(@RequestParam String channel, HttpServletRequest request) {
        String ticket = webSocketAuthApi.issueTicket(tokenProvider.getToken(request), channel);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(Collections.singletonMap("ticket", ticket));
    }
}
