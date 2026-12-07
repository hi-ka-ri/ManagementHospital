import React, { useState } from 'react';
import Header from './Header';
import Sidebar from './Sidebar';
import { Outlet } from 'react-router-dom';
import AiChatWidget from '../common/AiChatWidget';

const AppLayout: React.FC = () => {
  const [collapsed, setCollapsed] = useState(false);
  return (
    <div className="flex flex-col h-screen overflow-hidden">
      <Header onMenuToggle={() => setCollapsed((c) => !c)} />
      <div className="flex flex-1 pt-[60px] overflow-hidden">
        <Sidebar collapsed={collapsed} />
        <main className="flex-1 overflow-y-auto bg-gray-50">
          <Outlet />
        </main>
      </div>
      <AiChatWidget />
    </div>
  );
};

export default AppLayout;
