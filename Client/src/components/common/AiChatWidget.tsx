import React, { useState, useEffect, useRef, useMemo } from 'react';
import { Bot, X, Send, RefreshCw, Sparkles, AlertTriangle, Loader2 } from 'lucide-react';
import { aiApi } from '../../services/api';
import { useAuth } from '../../context/AuthContext';

interface ChatMessage {
  sender: 'user' | 'ai';
  text: string;
  time: Date;
  variant?: 'default' | 'rate-limit' | 'error';
}

const buildWelcomeText = (role: 'ADMIN' | 'DOCTOR' | 'PATIENT', fullName: string): string => {
  if (role === 'ADMIN') {
    return `### 🖥️ Trợ lý Tra cứu Vận hành xin chào!\n\nChào Admin **${fullName}**. Tôi hỗ trợ tra cứu nhanh các số liệu quản trị phòng khám:\n\n* **Thống kê hệ thống**: Tổng số tài khoản, lịch hẹn và cảnh báo thuốc sắp hết.\n* **Kiểm tra kho thuốc**: Xem danh mục thuốc và số lượng tồn kho.\n* **Tổng số lịch hẹn**: Xem thống kê lịch hẹn theo trạng thái.`;
  }
  if (role === 'DOCTOR') {
    return `### 🩺 Trợ lý Tra cứu Lâm sàng xin chào!\n\nChào Bác sĩ **${fullName}**. Tôi hỗ trợ tra cứu nhanh thông tin trong hệ thống:\n\n* **Lịch hẹn hôm nay**: Danh sách lịch khám trong ngày.\n* **Danh sách bệnh nhân**: Bệnh nhân đã tiếp nhận.\n* **Xem tồn kho thuốc**: Tra cứu số lượng thuốc hiện có trong kho.`;
  }
  return `### 🏥 Trợ lý Tra cứu MedCare+ xin chào!\n\nChào bạn **${fullName}**. Tôi hỗ trợ tra cứu thông tin có sẵn trong hệ thống:\n\n* **Xem lịch khám của tôi**: Tra cứu lịch hẹn sắp tới và lịch sử khám.\n* **Xem bệnh án của tôi**: Tra cứu hồ sơ đã được bác sĩ ghi nhận.\n* **Xem đơn thuốc của tôi**: Xem lại hướng dẫn dùng thuốc trong hồ sơ gần nhất.\n* **Danh sách bác sĩ**: Xem bác sĩ đang hoạt động để đặt lịch khám.`;
};

const parseMarkdown = (text: string) => {
  const lines = text.split('\n');
  const elements: React.ReactNode[] = [];
  let tableLines: string[] = [];

  const flushTable = (linesToParse: string[], key: number) => {
    if (linesToParse.length < 2) return null;
    const headerRow = linesToParse[0]
      .split('|')
      .map((x) => x.trim())
      .filter((_, idx, arr) => idx > 0 && idx < arr.length - 1);
    const bodyRows = linesToParse.slice(2).map((line) =>
      line
        .split('|')
        .map((x) => x.trim())
        .filter((_, idx, arr) => idx > 0 && idx < arr.length - 1)
    );

    return (
      <div key={`table-${key}`} className="overflow-x-auto my-2 border border-blue-100 rounded-lg shadow-sm">
        <table className="w-full text-xs text-gray-700 bg-white">
          <thead>
            <tr className="bg-blue-50/50">
              {headerRow.map((col, idx) => (
                <th key={idx} className="px-3 py-2 text-left font-bold text-blue-900 border-b border-blue-100">
                  {col}
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            {bodyRows.map((row, rIdx) => (
              <tr key={rIdx} className="hover:bg-blue-50/20 transition-colors">
                {row.map((col, cIdx) => (
                  <td key={cIdx} className="px-3 py-1.5 border-b border-gray-50 max-w-[200px] truncate">
                    {col.startsWith('**') && col.endsWith('**') ? <strong>{col.replace(/\*\*/g, '')}</strong> : col}
                  </td>
                ))}
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    );
  };

  const parseInline = (chunk: string): React.ReactNode => {
    if (!chunk.includes('**')) return chunk;
    const parts = chunk.split('**');
    return parts.map((part, index) =>
      index % 2 === 1 ? (
        <strong key={index} className="text-gray-900 font-bold">
          {part}
        </strong>
      ) : (
        part
      )
    );
  };

  lines.forEach((line, index) => {
    const trimmed = line.trim();

    if (trimmed.startsWith('|')) {
      tableLines.push(trimmed);
      return;
    } else if (tableLines.length > 0) {
      const table = flushTable(tableLines, index);
      if (table) elements.push(table);
      tableLines = [];
    }

    if (trimmed === '---') {
      elements.push(<hr key={index} className="my-2 border-gray-200" />);
    } else if (trimmed.startsWith('###')) {
      elements.push(
        <h4 key={index} className="text-[13px] font-bold text-gray-900 mt-2 mb-1 flex items-center gap-1">
          {parseInline(trimmed.replace('###', '').trim())}
        </h4>
      );
    } else if (trimmed.startsWith('* ') || trimmed.startsWith('- ')) {
      elements.push(
        <li key={index} className="text-xs text-gray-700 ml-4 list-disc list-outside my-0.5 leading-relaxed">
          {parseInline(trimmed.substring(2).trim())}
        </li>
      );
    } else if (/^\d+\.\s/.test(trimmed)) {
      elements.push(
        <div key={index} className="text-xs text-gray-700 ml-3 my-1 leading-relaxed font-medium">
          {parseInline(trimmed)}
        </div>
      );
    } else if (trimmed === '') {
      elements.push(<div key={index} className="h-1.5" />);
    } else {
      elements.push(
        <p key={index} className="text-xs text-gray-700 leading-relaxed font-sans">
          {parseInline(line)}
        </p>
      );
    }
  });

  if (tableLines.length > 0) {
    const table = flushTable(tableLines, lines.length);
    if (table) elements.push(table);
  }

  return <div className="space-y-1">{elements}</div>;
};

const AiChatWidget: React.FC = () => {
  const { user, isAuthenticated } = useAuth();
  const [open, setOpen] = useState(false);
  const [chatHistory, setChatHistory] = useState<ChatMessage[]>([]);
  const [historyOwnerKey, setHistoryOwnerKey] = useState<string>('');
  const [input, setInput] = useState('');
  const [loading, setLoading] = useState(false);
  const [rateLimitNotice, setRateLimitNotice] = useState('');
  const scrollRef = useRef<HTMLDivElement>(null);

  const currentOwnerKey = user ? `${user.id}:${user.role}` : '';

  const welcomeMessage = useMemo<ChatMessage | null>(() => {
    if (!isAuthenticated || !user) return null;
    return {
      sender: 'ai',
      text: buildWelcomeText(user.role, user.fullName),
      time: new Date(),
    };
  }, [isAuthenticated, user]);

  const activeMessages = useMemo<ChatMessage[]>(() => {
    if (!welcomeMessage) return [];
    const userMessages = historyOwnerKey === currentOwnerKey ? chatHistory : [];
    return [welcomeMessage, ...userMessages];
  }, [welcomeMessage, historyOwnerKey, currentOwnerKey, chatHistory]);

  useEffect(() => {
    if (scrollRef.current) {
      scrollRef.current.scrollTop = scrollRef.current.scrollHeight;
    }
  }, [activeMessages, loading, open]);

  if (!isAuthenticated || !user) return null;

  const appendMessages = (next: ChatMessage[]) => {
    setHistoryOwnerKey(currentOwnerKey);
    setChatHistory((prev) => {
      const base = historyOwnerKey === currentOwnerKey ? prev : [];
      return [...base, ...next];
    });
  };

  const handleSend = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!input.trim() || loading) return;

    const userMsg = input.trim();
    setInput('');
    setRateLimitNotice('');
    appendMessages([{ sender: 'user', text: userMsg, time: new Date() }]);
    setLoading(true);

    try {
      const res = await aiApi.chat(userMsg);
      const reply = res.data?.data ?? res.data ?? 'Tôi chưa nhận diện được câu hỏi. Bạn vui lòng thử lại nhé!';
      appendMessages([{ sender: 'ai', text: reply, time: new Date() }]);
    } catch (err: unknown) {
      const apiErr = err as { response?: { status?: number; data?: { message?: string } } };
      const status = apiErr.response?.status;
      if (status === 429) {
        const limitMsg =
          apiErr.response?.data?.message ||
          'Bạn đã vượt quá giới hạn lượt hỏi trợ lý AI trong giờ này. Vui lòng thử lại sau.';
        setRateLimitNotice(limitMsg);
        appendMessages([
          {
            sender: 'ai',
            text: `⏳ **Đã đạt giới hạn truy vấn (429)**: ${limitMsg}`,
            time: new Date(),
            variant: 'rate-limit',
          },
        ]);
      } else {
        appendMessages([
          {
            sender: 'ai',
            text:
              apiErr.response?.data?.message ||
              '⚠️ Không thể kết nối với máy chủ AI lúc này. Vui lòng kiểm tra kết nối và thử lại sau.',
            time: new Date(),
            variant: 'error',
          },
        ]);
      }
    } finally {
      setLoading(false);
    }
  };

  const handleReset = () => {
    setHistoryOwnerKey(currentOwnerKey);
    setChatHistory([]);
    setRateLimitNotice('');
  };

  return (
    <div className="fixed bottom-6 right-6 z-50 flex flex-col items-end font-sans">
      {/* Chat Window Popup */}
      {open && (
        <div className="w-[360px] sm:w-[390px] h-[550px] bg-white/95 backdrop-blur-md rounded-2xl border border-blue-100 shadow-2xl overflow-hidden flex flex-col mb-4 transform scale-in transition-all duration-300 origin-bottom-right">
          {/* Header */}
          <div className="px-4 py-3 bg-gradient-to-r from-blue-600 to-indigo-600 text-white flex items-center justify-between shadow-md">
            <div className="flex items-center gap-2">
              <div className="w-8 h-8 rounded-full bg-white/20 flex items-center justify-center">
                <Sparkles size={16} />
              </div>
              <div>
                <h3 className="text-sm font-bold tracking-wide">Trợ lý Tra cứu AI</h3>
                <div className="flex items-center gap-1">
                  <span className="w-1.5 h-1.5 rounded-full bg-green-400 inline-block" />
                  <span className="text-[10px] text-blue-100">Hỗ trợ tra cứu hệ thống</span>
                </div>
              </div>
            </div>
            <div className="flex items-center gap-1.5">
              <button
                type="button"
                onClick={handleReset}
                className="p-1 rounded hover:bg-white/10 transition-colors text-blue-100 hover:text-white"
                title="Làm mới hội thoại"
              >
                <RefreshCw size={14} />
              </button>
              <button
                type="button"
                onClick={() => setOpen(false)}
                className="p-1 rounded hover:bg-white/10 transition-colors text-blue-100 hover:text-white"
                title="Đóng cửa sổ"
              >
                <X size={16} />
              </button>
            </div>
          </div>

          {/* Fixed Medical Disclaimer Banner */}
          <div
            id="ai-disclaimer-banner"
            className="px-3 py-2 bg-amber-50 border-b border-amber-200 text-[11px] text-amber-900 flex items-start gap-2 leading-snug"
          >
            <AlertTriangle size={14} className="text-amber-600 flex-shrink-0 mt-0.5" />
            <span>
              <strong>Chỉ mang tính tham khảo:</strong> Trợ lý AI không chẩn đoán hay kê đơn thuốc. Nếu có triệu chứng nguy hiểm, hãy gọi cấp cứu <strong>115</strong> hoặc đến cơ sở y tế gần nhất.
            </span>
          </div>

          {/* Rate-limit banner (HTTP 429) */}
          {rateLimitNotice && (
            <div
              id="ai-rate-limit-banner"
              className="px-3 py-2 bg-red-50 border-b border-red-200 text-[11px] text-red-800 flex items-center justify-between gap-2"
            >
              <span>{rateLimitNotice}</span>
              <button
                type="button"
                onClick={() => setRateLimitNotice('')}
                className="text-red-500 hover:text-red-700 flex-shrink-0"
                aria-label="Đóng thông báo giới hạn"
              >
                <X size={13} />
              </button>
            </div>
          )}

          {/* Messages list */}
          <div ref={scrollRef} className="flex-1 p-4 overflow-y-auto space-y-3 bg-gray-50/50">
            {activeMessages.map((msg, idx) => (
              <div key={idx} className={`flex ${msg.sender === 'user' ? 'justify-end' : 'justify-start'} fade-in`}>
                <div className="max-w-[85%] flex flex-col">
                  <div
                    className={`px-3 py-2.5 rounded-2xl shadow-sm text-xs ${
                      msg.sender === 'user'
                        ? 'bg-blue-600 text-white rounded-tr-none'
                        : msg.variant === 'rate-limit'
                        ? 'bg-amber-50 text-amber-950 border border-amber-200 rounded-tl-none'
                        : msg.variant === 'error'
                        ? 'bg-red-50 text-red-900 border border-red-200 rounded-tl-none'
                        : 'bg-white text-gray-800 border border-gray-100 rounded-tl-none'
                    }`}
                  >
                    {msg.sender === 'user' ? msg.text : parseMarkdown(msg.text)}
                  </div>
                  <span
                    className={`text-[9px] text-gray-400 mt-1 px-1 ${
                      msg.sender === 'user' ? 'text-right' : 'text-left'
                    }`}
                  >
                    {msg.time.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}
                  </span>
                </div>
              </div>
            ))}
            {loading && (
              <div
                id="ai-loading-indicator"
                className="flex justify-start items-center gap-2 text-gray-500 pl-2 py-1"
              >
                <Loader2 size={14} className="animate-spin text-blue-600" />
                <span className="text-[11px] italic text-gray-500">Đang tra cứu dữ liệu hệ thống...</span>
              </div>
            )}
          </div>

          {/* Input form */}
          <form onSubmit={handleSend} className="p-3 border-t border-gray-100 bg-white flex items-center gap-2" noValidate>
            <input
              id="ai-widget-input"
              className="flex-1 px-3 py-2 border border-gray-200 rounded-xl text-xs text-gray-800 placeholder:text-gray-400 outline-none focus:border-blue-500 transition-colors disabled:bg-gray-50"
              placeholder={loading ? 'Đang xử lý câu hỏi...' : 'Nhập câu hỏi tra cứu...'}
              value={input}
              onChange={(e) => setInput(e.target.value)}
              disabled={loading}
              autoComplete="off"
            />
            <button
              id="ai-widget-send-btn"
              type="submit"
              disabled={!input.trim() || loading}
              className="p-2 bg-blue-600 hover:bg-blue-700 disabled:bg-gray-200 disabled:text-gray-400 text-white rounded-xl transition-all shadow-md flex items-center justify-center flex-shrink-0"
              title="Gửi câu hỏi"
            >
              {loading ? <Loader2 size={15} className="animate-spin" /> : <Send size={15} />}
            </button>
          </form>
        </div>
      )}

      {/* Floating Button */}
      <button
        id="ai-assistant-toggle-btn"
        type="button"
        onClick={() => setOpen(!open)}
        className="w-12 h-12 bg-gradient-to-r from-blue-600 to-indigo-600 text-white rounded-full flex items-center justify-center shadow-lg shadow-blue-500/20 hover:scale-105 active:scale-95 transition-all relative group"
        title="Trợ lý Tra cứu AI"
      >
        <span className="absolute -inset-1 rounded-full bg-gradient-to-r from-blue-600 to-indigo-600 opacity-20 group-hover:animate-ping pointer-events-none" />
        {open ? <X size={20} /> : <Bot size={22} className="group-hover:rotate-6 transition-transform" />}
      </button>
    </div>
  );
};

export default AiChatWidget;
