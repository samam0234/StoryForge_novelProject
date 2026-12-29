package com.storyforge.client;

import com.storyforge.exception.AiServiceException;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 브라우저 세션 하나당 FastAPI 웹소켓 하나를 유지합니다.
 * 챕터 본문 스트림은 기존 SSE를 유지합니다.
 * 연결: LiveSessionHandler(브라우저 소켓) → 이 클래스 → FastAPI /internal/ws (app/api/v1/live.py)
 */
@Component
public class AiLiveClient {

    private static final Pattern ID = Pattern.compile("\"id\"\\s*:\\s*\"([^\"]*)\"");

    private final URI endpoint;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    /** storyforge.ai.base-url의 http를 ws로 바꿔 접속 주소를 만듭니다. */
    public AiLiveClient(AiServiceProperties properties) {
        String base = properties.baseUrl().replaceFirst("^http", "ws");
        if (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        this.endpoint = URI.create(base + "/internal/ws");
    }

    /** 새 AI 소켓을 엽니다. 5초 안에 열리지 않으면 AiServiceException입니다. */
    public Session open() {
        Session session = new Session();
        try {
            http.newWebSocketBuilder().buildAsync(endpoint, session).get(5, TimeUnit.SECONDS);
            session.opened.get(5, TimeUnit.SECONDS);
            return session;
        } catch (Exception e) {
            throw new AiServiceException("AI 실시간 연결에 실패했습니다.", e);
        }
    }

    /** 브라우저 세션 하나의 AI 연결. 요청 id로 응답의 짝을 찾습니다. */
    public final class Session implements WebSocket.Listener, AutoCloseable {
        private final CompletableFuture<WebSocket> opened = new CompletableFuture<>();
        // 요청 id → 응답을 기다리는 Future
        private final ConcurrentHashMap<String, CompletableFuture<String>> waiters = new ConcurrentHashMap<>();
        private final StringBuilder buffer = new StringBuilder();
        private volatile WebSocket socket;

        /** 요청 한 건을 보내고 같은 id의 응답을 최대 20초 기다립니다. */
        public String exchange(String json) {
            WebSocket current = socket;
            if (current == null) {
                throw new AiServiceException("AI 실시간 연결에 실패했습니다.", null);
            }
            Matcher matcher = ID.matcher(json);
            if (!matcher.find()) {
                throw new AiServiceException("실시간 요청에 id가 없습니다.", null);
            }
            CompletableFuture<String> done = new CompletableFuture<>();
            waiters.put(matcher.group(1), done);
            current.sendText(json, true);
            try {
                return done.get(20, TimeUnit.SECONDS);
            } catch (Exception e) {
                waiters.remove(matcher.group(1), done);
                throw new AiServiceException("AI 실시간 연결에 실패했습니다.", e);
            }
        }

        @Override
        public void onOpen(WebSocket webSocket) {
            socket = webSocket;
            opened.complete(webSocket);
            webSocket.request(1);
        }

        /** 나뉘어 온 조각을 모아 한 메시지가 되면 기다리던 exchange를 깨웁니다. */
        @Override
        public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
            String message = null;
            synchronized (buffer) {
                buffer.append(data);
                if (last) {
                    message = buffer.toString();
                    buffer.setLength(0);
                }
            }
            webSocket.request(1);
            if (message != null) {
                Matcher matcher = ID.matcher(message);
                CompletableFuture<String> done = matcher.find() ? waiters.remove(matcher.group(1)) : null;
                if (done != null) {
                    done.complete(message);
                }
            }
            return null;
        }

        /** 연결 오류가 나면 기다리던 요청을 모두 실패시킵니다. */
        @Override
        public void onError(WebSocket webSocket, Throwable error) {
            opened.completeExceptionally(error);
            waiters.forEach((id, done) -> done.completeExceptionally(error));
            waiters.clear();
        }

        /** 브라우저 소켓이 닫힐 때 LiveSessionHandler가 부릅니다. */
        @Override
        public void close() {
            WebSocket current = socket;
            if (current != null) {
                current.sendClose(WebSocket.NORMAL_CLOSURE, "bye");
            }
            waiters.forEach((id, done) -> done.completeExceptionally(new IllegalStateException("연결이 닫혔습니다.")));
            waiters.clear();
        }
    }
}
