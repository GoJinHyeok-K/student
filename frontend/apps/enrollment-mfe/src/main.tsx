import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { BrowserRouter, Route, Routes, useParams } from 'react-router-dom';
import { MyEnrollmentsPage } from './pages/MyEnrollmentsPage';
import { RosterPage } from './pages/RosterPage';

// remote 단독 실행용 (개발 편의). shell에서 불러갈 때는 쓰이지 않는다.
// 로그인 화면·테마는 shell이 맡는다. 단독 실행(3002)은 origin이 달라 shell(3000)에서 로그인한 토큰을 읽지 못한다
function RosterRoute() {
  const { sessionId } = useParams();
  return <RosterPage sessionId={Number(sessionId)} />;
}

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <BrowserRouter>
      <Routes>
        <Route path="/" element={<MyEnrollmentsPage />} />
        <Route path="/admin/sessions/:sessionId/roster" element={<RosterRoute />} />
      </Routes>
    </BrowserRouter>
  </StrictMode>,
);
