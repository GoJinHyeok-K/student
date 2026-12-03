import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { BrowserRouter, Route, Routes, useNavigate, useParams } from 'react-router-dom';
import { CourseDetailPage } from './pages/CourseDetailPage';
import { CourseListPage } from './pages/CourseListPage';

// remote 단독 실행용 (개발 편의). shell에서 불러갈 때는 쓰이지 않는다.
// 로그인·테마·레이아웃은 shell이 맡으므로 여기서 ThemeProvider를 만들지 않는다 (경계 ②)
function ListRoute() {
  const navigate = useNavigate();
  return <CourseListPage onSelect={(id) => navigate(`/courses/${id}`)} />;
}

function DetailRoute() {
  const { courseId } = useParams();
  const navigate = useNavigate();
  return <CourseDetailPage courseId={Number(courseId)} onBack={() => navigate('/')} />;
}

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <BrowserRouter>
      <Routes>
        <Route path="/" element={<ListRoute />} />
        <Route path="/courses/:courseId" element={<DetailRoute />} />
      </Routes>
    </BrowserRouter>
  </StrictMode>,
);
