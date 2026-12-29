import { Injectable, inject, signal } from '@angular/core';
import { AuthService } from '../auth/auth.service';
import { GuideReply } from '../models/community';

/** 챕터 생성 SSE와 별도로, 가이드와 장면 개척만 주고받는 웹소켓입니다. */
export interface ScoutDirection {
  title: string;
  causalLink: string;
  nextAction: string;
  avoid: string;
  carry?: string[];
  opening?: string;
}

/** 응답을 기다리는 요청 하나 */
interface Waiter {
  resolve: (value: GuideReply & { directions?: ScoutDirection[] }) => void;
  reject: (error: Error) => void;
  timer: ReturnType<typeof setTimeout>;
}

/**
 * 가이드챗과 장면 개척의 실시간 연결. 요청마다 id를 붙여 보내고, 같은 id의 응답과 짝을 맞춥니다.
 * 연결: GuideChatComponent, ChapterWorkspacePage.scout → 이 클래스 → LiveSessionHandler(/api/v1/ws) → FastAPI
 */
@Injectable({ providedIn: 'root' })
export class LiveChannel {
  private readonly auth = inject(AuthService);
  private socket: WebSocket | null = null;
  private seq = 0;
  /** 요청 id → 기다리는 요청 */
  private readonly pending = new Map<string, Waiter>();
  readonly connected = signal(false);

  isOpen(): boolean {
    return typeof WebSocket !== 'undefined' && this.socket?.readyState === WebSocket.OPEN;
  }

  /** 로그인 토큰이 있을 때만 백엔드 `/api/v1/ws`로 연결합니다. FastAPI 주소는 쓰지 않습니다. */
  connect(): void {
    const token = this.auth.token();
    if (!token || typeof WebSocket === 'undefined') return;
    if (this.socket && (this.socket.readyState === WebSocket.OPEN || this.socket.readyState === WebSocket.CONNECTING)) return;
    try {
      // 브라우저 웹소켓은 헤더를 붙일 수 없어 토큰을 쿼리로 보냅니다. 서버의 WebSocketTokenFilter가 이 경로에서만 받습니다.
      const url = `${location.origin.replace(/^http/, 'ws')}/api/v1/ws?access_token=${encodeURIComponent(token)}`;
      const socket = new WebSocket(url);
      this.socket = socket;
      socket.addEventListener('open', () => this.connected.set(true));
      socket.addEventListener('message', (event) => this.onMessage(String(event.data)));
      socket.addEventListener('close', () => {
        this.connected.set(false);
        // 연결이 끊기면 기다리던 요청을 모두 실패시켜 화면이 멈추지 않게 합니다.
        this.failAll(new Error('실시간 연결이 닫혔습니다.'));
        if (this.socket === socket) this.socket = null;
      });
    } catch {
      this.socket = null;
    }
  }

  /** 토큰이 없으면 바로 false입니다. 있으면 연결이 열릴 때까지 짧게 기다립니다. */
  whenOpen(timeoutMs = 1200): Promise<boolean> {
    if (this.isOpen()) return Promise.resolve(true);
    this.connect();
    const socket = this.socket;
    if (!socket) return Promise.resolve(false);
    return new Promise((resolve) => {
      const timer = setTimeout(() => resolve(this.isOpen()), timeoutMs);
      const finish = (open: boolean) => {
        clearTimeout(timer);
        resolve(open);
      };
      socket.addEventListener('open', () => finish(true), { once: true });
      socket.addEventListener('close', () => finish(false), { once: true });
    });
  }

  /** 가이드챗 질문. 실패하면 GuideChatComponent가 HTTP(CommunityApi.guide)로 다시 보냅니다. */
  guide(message: string): Promise<GuideReply> {
    return this.request({ op: 'guide', message }).then((body) => ({ reply: body.reply, actions: body.actions ?? [] }));
  }

  /** 장면 개척: 다음 장면의 방향 제안을 받습니다. 원고는 바꾸지 않습니다. */
  scout(projectId: number): Promise<{ directions: ScoutDirection[] }> {
    return this.request({ op: 'scout', projectId }).then((body) => ({ directions: body.directions ?? [] }));
  }

  /** 요청을 보내고 응답을 최대 20초 기다립니다. */
  private request(body: object): Promise<GuideReply & { directions?: ScoutDirection[] }> {
    if (!this.isOpen() || !this.socket) return Promise.reject(new Error('실시간 연결이 없습니다.'));
    const id = String(++this.seq);
    return new Promise((resolve, reject) => {
      const timer = setTimeout(() => {
        this.pending.delete(id);
        reject(new Error('응답 시간이 초과되었습니다.'));
      }, 20000);
      this.pending.set(id, { resolve, reject, timer });
      this.socket?.send(JSON.stringify({ ...body, id }));
    });
  }

  /** 받은 메시지의 id로 기다리던 요청을 찾아 완료하거나 실패시킵니다. 짝이 없으면 버립니다. */
  private onMessage(raw: string): void {
    let body: { id?: string; op?: string; message?: string; reply?: string; actions?: GuideReply['actions']; directions?: ScoutDirection[] };
    try {
      body = JSON.parse(raw) as typeof body;
    } catch {
      return;
    }
    const wait = body.id ? this.pending.get(body.id) : undefined;
    if (!wait || !body.id) return;
    clearTimeout(wait.timer);
    this.pending.delete(body.id);
    if (body.op === 'error') wait.reject(new Error(body.message || '요청을 처리하지 못했습니다.'));
    else wait.resolve(body as GuideReply & { directions?: ScoutDirection[] });
  }

  /** 기다리던 요청을 모두 실패로 끝냅니다. */
  private failAll(error: Error): void {
    for (const wait of this.pending.values()) {
      clearTimeout(wait.timer);
      wait.reject(error);
    }
    this.pending.clear();
  }
}
