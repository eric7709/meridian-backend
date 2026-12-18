package com.app.meridian.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/**
 * The STOMP broker is kept only so the existing {@code *Events} classes can publish without errors; nobody
 * may listen to it.
 *
 * <p>/ws is a public endpoint, and the topics carry full records (student profiles with medical notes and
 * guardians, user emails, fee payments, audit logs) from every branch. A STOMP subscription is not
 * authenticated and the simple broker does not know about branches, so letting a client subscribe would
 * hand any visitor every branch's data. The frontend does not use STOMP; live updates for signed-in users
 * go through {@code /api/meridian/realtime/stream}, which is authenticated and branch-aware.
 *
 * <p>If a STOMP client is ever needed, authenticate it on CONNECT and publish to per-branch destinations
 * before lifting this.
 */
@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker("/topic");
        registry.setApplicationDestinationPrefixes("/app");
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws").setAllowedOriginPatterns("*");
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(new ChannelInterceptor() {
            @Override
            public Message<?> preSend(Message<?> message, MessageChannel channel) {
                StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
                if (accessor != null && StompCommand.SUBSCRIBE.equals(accessor.getCommand())) {
                    throw new AccessDeniedException("Live topics are not available to clients");
                }
                return message;
            }
        });
    }
}
