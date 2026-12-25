import React, { useEffect, useRef, useState, useCallback } from 'react';
import { useNavigate } from 'react-router-dom';
import { Bell, CheckCheck, Circle, X } from 'lucide-react';
import { notificationApi } from '../../services/api';
import { useAuth } from '../../context/AuthContext';
import type { NotificationItem } from '../../types';

const API_BASE = import.meta.env.VITE_API_URL || '';

const NotificationBell: React.FC = () => {
  const { user, token } = useAuth();
  const navigate = useNavigate();

  const [open, setOpen] = useState(false);
  const [items, setItems] = useState<NotificationItem[]>([]);
  const [unreadCount, setUnreadCount] = useState(0);
  const [liveToast, setLiveToast] = useState<NotificationItem | null>(null);
  const containerRef = useRef<HTMLDivElement>(null);

  const loadNotifications = useCallback(async () => {
    if (!user) return;
    try {
      const [listRes, countRes] = await Promise.all([
        notificationApi.getMyNotifications(),
        notificationApi.getUnreadCount(),
      ]);
      setItems(listRes.data?.data ?? listRes.data ?? []);
      setUnreadCount(countRes.data?.data?.unreadCount ?? countRes.data?.unreadCount ?? 0);
    } catch {
      // ignore transient poll errors
    }
  }, [user]);

  useEffect(() => {
    loadNotifications();
  }, [loadNotifications]);

  // Authenticated SSE stream via fetch ReadableStream (keeps JWT out of URLs)
  useEffect(() => {
    if (!user || !token) return;
    let active = true;
    let controller = new AbortController();
    let reconnectTimer: number | null = null;

    const connectSse = async () => {
      if (!active) return;
      controller = new AbortController();
      try {
        const res = await fetch(`${API_BASE}/api/v1/notifications/stream`, {
          method: 'GET',
          headers: {
            Authorization: `Bearer ${token}`,
            Accept: 'text/event-stream',
          },
          signal: controller.signal,
        });
        if (!res.ok || !res.body) {
          throw new Error(`SSE HTTP ${res.status}`);
        }
        const reader = res.body.getReader();
        const decoder = new TextDecoder('utf-8');
        let buffer = '';
        let currentEvent = 'message';

        while (active) {
          const { done, value } = await reader.read();
          if (done) break;
          buffer += decoder.decode(value, { stream: true });
          const lines = buffer.split(/\r?\n/);
          buffer = lines.pop() ?? '';

          for (const line of lines) {
            if (line.startsWith('event:')) {
              currentEvent = line.slice(6).trim();
            } else if (line.startsWith('data:')) {
              const raw = line.slice(5).trim();
              if (currentEvent === 'notification' && raw) {
                try {
                  const notif: NotificationItem = JSON.parse(raw);
                  setItems((prev) => [notif, ...prev.filter((p) => p.id !== notif.id)].slice(0, 30));
                  setUnreadCount((c) => c + 1);
                  setLiveToast(notif);
                  window.setTimeout(() => {
                    setLiveToast((curr) => (curr?.id === notif.id ? null : curr));
                  }, 6000);
                } catch {
                  // ignore malformed event data
                }
              }
              currentEvent = 'message';
            }
          }
        }
      } catch {
        // retry silently after short delay if still mounted
      }
      if (active) {
        reconnectTimer = window.setTimeout(connectSse, 5000);
      }
    };

    connectSse();
    return () => {
      active = false;
      controller.abort();
      if (reconnectTimer !== null) window.clearTimeout(reconnectTimer);
    };
  }, [user, token]);

  // Close dropdown on outside click
  useEffect(() => {
    const onClick = (e: MouseEvent) => {
      if (containerRef.current && !containerRef.current.contains(e.target as Node)) {
        setOpen(false);
      }
    };
    document.addEventListener('mousedown', onClick);
    return () => document.removeEventListener('mousedown', onClick);
  }, []);

  const handleOpenItem = async (item: NotificationItem) => {
    if (!item.read) {
      try {
        await notificationApi.markAsRead(item.id);
        setItems((prev) => prev.map((x) => (x.id === item.id ? { ...x, read: true } : x)));
        setUnreadCount((c) => Math.max(0, c - 1));
      } catch {
        // ignore
      }
    }
    setOpen(false);
    if (item.linkUrl) {
      navigate(item.linkUrl);
    }
  };

  const handleMarkAllRead = async () => {
    try {
      await notificationApi.markAllAsRead();
      setItems((prev) => prev.map((x) => ({ ...x, read: true })));
      setUnreadCount(0);
    } catch {
      // ignore
    }
  };

  return (
    <>
      <div className="relative" ref={containerRef}>
        <button
          id="notification-bell-btn"
          type="button"
          onClick={() => {
            setOpen((v) => !v);
            if (!open) loadNotifications();
          }}
          className="relative p-2 rounded-lg text-gray-500 hover:bg-blue-50 hover:text-blue-600 transition-colors"
          title="Thông báo tức thời"
        >
          <Bell size={19} />
          {unreadCount > 0 && (
            <span className="absolute -top-0.5 -right-0.5 min-w-[18px] h-[18px] px-1 rounded-full bg-red-600 text-white text-[10px] font-bold flex items-center justify-center">
              {unreadCount > 99 ? '99+' : unreadCount}
            </span>
          )}
        </button>

        {open && (
          <div className="absolute right-0 mt-2 w-80 sm:w-96 bg-white rounded-2xl border border-gray-200 shadow-xl z-[200] overflow-hidden">
            <div className="px-4 py-3 border-b border-gray-100 flex items-center justify-between bg-slate-50/70">
              <div className="font-bold text-sm text-gray-900">
                Thông báo ({unreadCount} chưa đọc)
              </div>
              {unreadCount > 0 && (
                <button
                  type="button"
                  onClick={handleMarkAllRead}
                  className="inline-flex items-center gap-1 text-xs font-semibold text-blue-600 hover:text-blue-700"
                >
                  <CheckCheck size={14} /> Đọc tất cả
                </button>
              )}
            </div>

            <div className="max-h-96 overflow-y-auto divide-y divide-gray-100">
              {items.length === 0 ? (
                <div className="py-10 text-center text-xs text-gray-400">
                  Chưa có thông báo nào.
                </div>
              ) : (
                items.map((n) => (
                  <button
                    key={n.id}
                    type="button"
                    onClick={() => handleOpenItem(n)}
                    className={`w-full text-left px-4 py-3 hover:bg-slate-50 transition-colors flex items-start gap-2.5 ${
                      !n.read ? 'bg-blue-50/40' : 'bg-white'
                    }`}
                  >
                    <Circle
                      size={8}
                      className={`mt-1.5 flex-shrink-0 ${
                        !n.read ? 'fill-blue-600 text-blue-600' : 'text-transparent'
                      }`}
                    />
                    <div className="min-w-0 flex-1">
                      <div className={`text-xs ${!n.read ? 'font-bold text-gray-900' : 'font-medium text-gray-700'}`}>
                        {n.title}
                      </div>
                      <div className="text-xs text-gray-600 mt-0.5 line-clamp-2">{n.message}</div>
                      <div className="text-[10px] text-gray-400 mt-1">
                        {new Date(n.createdAt).toLocaleString('vi-VN', { dateStyle: 'short', timeStyle: 'short' })}
                      </div>
                    </div>
                  </button>
                ))
              )}
            </div>
          </div>
        )}
      </div>

      {/* Instant Live SSE Popup Toast (< 2s delivery feedback) */}
      {liveToast && (
        <div className="fixed bottom-5 right-5 z-[300] max-w-sm bg-white border border-blue-200 shadow-xl rounded-2xl p-4 flex items-start gap-3">
          <div className="w-8 h-8 rounded-xl bg-blue-600 text-white flex items-center justify-center flex-shrink-0">
            <Bell size={16} />
          </div>
          <div className="flex-1 min-w-0">
            <div className="text-xs font-bold text-gray-900">{liveToast.title}</div>
            <p className="text-xs text-gray-600 mt-0.5">{liveToast.message}</p>
            {liveToast.linkUrl && (
              <button
                type="button"
                onClick={() => {
                  const target = liveToast;
                  setLiveToast(null);
                  handleOpenItem(target);
                }}
                className="text-xs font-semibold text-blue-600 hover:underline mt-1.5"
              >
                Xem chi tiết →
              </button>
            )}
          </div>
          <button
            type="button"
            onClick={() => setLiveToast(null)}
            className="text-gray-400 hover:text-gray-600"
          >
            <X size={15} />
          </button>
        </div>
      )}
    </>
  );
};

export default NotificationBell;
