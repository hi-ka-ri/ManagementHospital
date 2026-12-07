import React, { useState, useEffect, useRef } from 'react';
import { Bot, X, Send, RefreshCw, Sparkles } from 'lucide-react';
import { aiApi } from '../../services/api';
import { useAuth } from '../../context/AuthContext';

interface ChatMessage {
  sender: 'user' | 'ai';
  text: string;
  time: Date;
}

const parseMarkdown = (text: string) => {
  const lines = text.split('\n');
  const elements: React.ReactNode[] = [];
  let tableLines: string[] = [];

  const flushTable = (linesToParse: string[], key: number) => {
    if (linesToParse.length < 2) return null;
    const headerRow = linesToParse[0].split('|').map(x => x.trim()).filter((_, idx, arr) => idx > 0 && idx < arr.length - 1);
    const bodyRows = linesToParse.slice(2).map(line =>
      line.split('|').map(x => x.trim()).filter((_, idx, arr) => idx > 0 && idx < arr.length - 1)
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
    return parts.map((part, index) => (index % 2 === 1 ? <strong key={index} className="text-gray-900 font-bold">{part}</strong> : part));
  };

  lines.forEach((line, index) => {
    const trimmed = line.trim();

    // Check if line is a table row
    if (trimmed.startsWith('|')) {
      tableLines.push(trimmed);
      return;
    } else if (tableLines.length > 0) {
      const table = flushTable(tableLines, index);
      if (table) elements.push(table);
      tableLines = [];
    }

    if (trimmed.startsWith('###')) {
      elements.push(
        <h4 key={index} className="text-[13px] font-bold text-gray-900 mt-3 mb-1 flex items-center gap-1">
          {parseInline(trimmed.replace('###', '').trim())}
        </h4>
      );
    } else if (trimmed.startsWith('*')) {
      elements.push(
        <li key={index} className="text-xs text-gray-700 ml-4 list-disc list-outside my-0.5 leading-relaxed">
          {parseInline(trimmed.substring(1).trim())}
        </li>
      );
    } else if (trimmed.startsWith('1.') || trimmed.startsWith('2.') || trimmed.startsWith('3.') || trimmed.startsWith('4.')) {
      elements.push(
        <div key={index} className="text-xs text-gray-700 ml-4 my-1 leading-relaxed font-medium">
          {parseInline(trimmed)}
        </div>
      );
    } else if (trimmed === '') {
      elements.push(<div key={index} className="h-2" />);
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
  const [messages, setMessages] = useState<ChatMessage[]>([]);
  const [input, setInput] = useState('');
  const [loading, setLoading] = useState(false);
  const scrollRef = useRef<HTMLDivElement>(null);

  // Initialize personalized welcome messages based on Role
  useEffect(() => {
    if (!isAuthenticated || !user) {
      setMessages([]);
      return;
    }

    let welcomeText = '';
    if (user.role === 'ADMIN') {
      welcomeText = `### 🖥️ Trợ lý Vận hành AI xin chào!\n\nChào Admin **${user.fullName}**. Tôi có thể hỗ trợ bạn theo dõi nhanh các thông số quản trị phòng khám:\n\n* **Thống kê hệ thống**: Tổng số tài khoản, số lịch hẹn đặt khám.\n* **Kiểm tra kho thuốc**: Xem danh mục thuốc và số lượng tồn kho.\n\n*Bạn muốn hỏi gì về hệ thống hôm nay không?*`;
    } else if (user.role === 'DOCTOR') {
      welcomeText = `### 🩺 Trợ lý Lâm sàng AI xin chào!\n\nChào Bác sĩ **${user.fullName}**. Hôm nay tôi có thể hỗ trợ bác sĩ các nghiệp vụ sau:\n\n* **Lịch hẹn hôm nay**: Tóm tắt danh sách bệnh nhân đặt lịch trong ngày.\n* **Xem tồn kho thuốc**: Tra cứu số lượng thuốc khả dụng để kê đơn thuốc.\n* **Tư vấn chẩn đoán**: Gợi ý đơn thuốc điều trị các bệnh lý phổ biến.\n\n*Bác sĩ vui lòng nhập câu hỏi để tôi hỗ trợ nhé!*`;
    } else {
      welcomeText = `### 🏥 Bác sĩ Tư vấn AI xin chào!\n\nChào bạn **${user.fullName}**. Tôi là bác sĩ hỗ trợ trực tuyến của phòng khám. Tôi có thể giúp bạn tra cứu:\n\n* **Xem lịch khám của tôi**: Tra cứu lịch hẹn đã đặt.\n* **Xem bệnh án của tôi**: Tra cứu kết quả chẩn đoán gần đây.\n* **Hướng dẫn uống thuốc**: Xem hướng dẫn liều dùng đợt khám vừa qua.\n* **Tìm danh sách bác sĩ** chuyên khoa.\n\n*Hãy cho tôi biết triệu chứng hoặc thắc mắc của bạn nhé!*`;
    }

    setMessages([
      {
        sender: 'ai',
        text: welcomeText,
        time: new Date(),
      },
    ]);
  }, [user, isAuthenticated]);

  // Scroll to bottom when new messages arrive
  useEffect(() => {
    if (scrollRef.current) {
      scrollRef.current.scrollTop = scrollRef.current.scrollHeight;
    }
  }, [messages, loading, open]);

  if (!isAuthenticated || !user) return null;

  const handleSend = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!input.trim() || loading) return;

    const userMsg = input.trim();
    setInput('');
    setMessages((prev) => [...prev, { sender: 'user', text: userMsg, time: new Date() }]);
    setLoading(true);

    try {
      const res = await aiApi.chat(userMsg);
      const reply = res.data?.data ?? res.data ?? 'Tôi chưa nhận diện được câu hỏi. Bạn vui lòng thử lại nhé!';
      setMessages((prev) => [...prev, { sender: 'ai', text: reply, time: new Date() }]);
    } catch {
      setMessages((prev) => [
        ...prev,
        {
          sender: 'ai',
          text: '⚠️ Không thể kết nối với máy chủ AI. Vui lòng kiểm tra lại kết nối mạng.',
          time: new Date(),
        },
      ]);
    } finally {
      setLoading(false);
    }
  };

  const handleReset = () => {
    if (!user) return;
    setMessages([
      {
        sender: 'ai',
        text: `Đã làm mới cuộc trò chuyện. Tôi có thể hỗ trợ gì khác cho bạn không, **${user.fullName}**?`,
        time: new Date(),
      },
    ]);
  };

  return (
    <div className="fixed bottom-6 right-6 z-50 flex flex-col items-end font-sans">
      {/* Chat Window Popup */}
      {open && (
        <div className="w-[360px] sm:w-[380px] h-[520px] bg-white/95 backdrop-blur-md rounded-2xl border border-blue-100 shadow-2xl overflow-hidden flex flex-col mb-4 transform scale-in transition-all duration-300 origin-bottom-right">
          {/* Header */}
          <div className="px-4 py-3 bg-gradient-to-r from-blue-600 to-indigo-600 text-white flex items-center justify-between shadow-md">
            <div className="flex items-center gap-2">
              <div className="w-8 h-8 rounded-full bg-white/20 flex items-center justify-center animate-pulse">
                <Sparkles size={16} />
              </div>
              <div>
                <h3 className="text-sm font-bold tracking-wide">Trợ lý AI Clinic</h3>
                <div className="flex items-center gap-1">
                  <span className="w-1.5 h-1.5 rounded-full bg-green-400 inline-block animate-ping" />
                  <span className="text-[10px] text-blue-100">Đang trực tuyến</span>
                </div>
              </div>
            </div>
            <div className="flex items-center gap-1.5">
              <button
                onClick={handleReset}
                className="p-1 rounded hover:bg-white/10 transition-colors text-blue-100 hover:text-white"
                title="Làm mới hội thoại"
              >
                <RefreshCw size={14} />
              </button>
              <button
                onClick={() => setOpen(false)}
                className="p-1 rounded hover:bg-white/10 transition-colors text-blue-100 hover:text-white"
              >
                <X size={16} />
              </button>
            </div>
          </div>

          {/* Messages list */}
          <div ref={scrollRef} className="flex-1 p-4 overflow-y-auto space-y-3 bg-gray-50/50">
            {messages.map((msg, idx) => (
              <div key={idx} className={`flex ${msg.sender === 'user' ? 'justify-end' : 'justify-start'} fade-in`}>
                <div className="max-w-[85%] flex flex-col">
                  <div
                    className={`px-3 py-2.5 rounded-2xl shadow-sm text-xs ${
                      msg.sender === 'user'
                        ? 'bg-blue-600 text-white rounded-tr-none'
                        : 'bg-white text-gray-800 border border-gray-100 rounded-tl-none'
                    }`}
                  >
                    {msg.sender === 'user' ? msg.text : parseMarkdown(msg.text)}
                  </div>
                  <span className={`text-[9px] text-gray-400 mt-1 px-1 ${msg.sender === 'user' ? 'text-right' : 'text-left'}`}>
                    {msg.time.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}
                  </span>
                </div>
              </div>
            ))}
            {loading && (
              <div className="flex justify-start items-center gap-2 text-gray-500 pl-2">
                <span className="w-1.5 h-1.5 rounded-full bg-blue-500 animate-bounce" />
                <span className="w-1.5 h-1.5 rounded-full bg-blue-500 animate-bounce [animation-delay:0.2s]" />
                <span className="w-1.5 h-1.5 rounded-full bg-blue-500 animate-bounce [animation-delay:0.4s]" />
                <span className="text-[10px] italic text-gray-400">AI đang phân tích dữ liệu...</span>
              </div>
            )}
          </div>

          {/* Input form */}
          <form onSubmit={handleSend} className="p-3 border-t border-gray-100 bg-white flex items-center gap-2">
            <input
              id="ai-widget-input"
              className="flex-1 px-3 py-2 border border-gray-200 rounded-xl text-xs text-gray-800 placeholder:text-gray-400 outline-none focus:border-blue-500 transition-colors"
              placeholder="Nhập câu hỏi của bạn..."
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
            >
              <Send size={15} />
            </button>
          </form>
        </div>
      )}

      {/* Floating Button */}
      <button
        id="ai-assistant-toggle-btn"
        onClick={() => setOpen(!open)}
        className="w-12 h-12 bg-gradient-to-r from-blue-600 to-indigo-600 text-white rounded-full flex items-center justify-center shadow-lg shadow-blue-500/20 hover:scale-105 active:scale-95 transition-all relative group"
        title="Trợ lý AI Clinic"
      >
        {/* Ring waves */}
        <span className="absolute -inset-1 rounded-full bg-gradient-to-r from-blue-600 to-indigo-600 opacity-20 group-hover:animate-ping pointer-events-none" />
        
        {open ? <X size={20} /> : <Bot size={22} className="group-hover:rotate-6 transition-transform" />}
      </button>
    </div>
  );
};

export default AiChatWidget;
