import { Link as RouterLink, Navigate, Route, Routes, useLocation, useNavigate, useParams } from 'react-router-dom';
import { AppBar, Avatar, Box, Button, Chip, Container, Stack, Tab, Tabs, Toolbar, Typography } from '@mui/material';
import { useAuth } from './auth/AuthContext';
import { LoginPage } from './auth/LoginPage';
import { RequireAuth } from './auth/RequireAuth';
import { EnrollButton } from './enrollment/EnrollButton';
import { MyEnrollmentsPage } from './enrollment/MyEnrollmentsPage';
import { RosterPage } from './enrollment/RosterPage';
import { AdminCoursePage } from './pages/AdminCoursePage';
import { CourseDetailPage, type SessionAction } from './pages/CourseDetailPage';
import { CourseListPage } from './pages/CourseListPage';

function Logo() {
  return (
    <Stack direction="row" spacing={1.25} sx={{ alignItems: 'center' }}>
      <Box
        sx={{
          width: 34,
          height: 34,
          borderRadius: '10px',
          background: 'linear-gradient(135deg, #818CF8 0%, #4F46E5 50%, #3730A3 100%)',
          boxShadow: '0 4px 10px -2px rgba(79,70,229,0.45), inset 0 1px 0 rgba(255,255,255,0.3)',
          color: '#fff',
          display: 'grid',
          placeItems: 'center',
          fontWeight: 800,
          fontSize: 17,
          letterSpacing: '-0.04em',
        }}
      >
        E
      </Box>
      <Typography sx={{ fontWeight: 800, fontSize: 19, letterSpacing: '-0.03em' }}>
        EduHub
      </Typography>
    </Stack>
  );
}

/** 임직원 목록 위의 큰 머리말 */
function Hero() {
  return (
    <Box
      sx={{
        position: 'relative',
        overflow: 'hidden',
        borderRadius: 5,
        px: { xs: 3, md: 6 },
        py: { xs: 4, md: 6 },
        mb: 4,
        color: '#fff',
        background:
          'radial-gradient(1200px 400px at 85% -20%, rgba(129,140,248,0.55), transparent 60%), radial-gradient(600px 300px at 0% 120%, rgba(34,211,238,0.35), transparent 60%), linear-gradient(135deg, #1E1B4B 0%, #312E81 45%, #4338CA 100%)',
        '&::after': {
          content: '""',
          position: 'absolute',
          inset: 0,
          backgroundImage:
            'linear-gradient(rgba(255,255,255,0.06) 1px, transparent 1px), linear-gradient(90deg, rgba(255,255,255,0.06) 1px, transparent 1px)',
          backgroundSize: '32px 32px',
          maskImage: 'radial-gradient(ellipse at 80% 20%, #000 0%, transparent 65%)',
          pointerEvents: 'none',
        },
      }}
    >
      <Box sx={{ position: 'relative', zIndex: 1, maxWidth: 640 }}>
        <Chip
          label="2026 하반기 교육과정 모집 중"
          size="small"
          sx={{ bgcolor: 'rgba(255,255,255,0.14)', color: '#E0E7FF', border: '1px solid rgba(255,255,255,0.2)', mb: 2.5 }}
        />
        <Typography variant="h3" component="h1" sx={{ fontSize: { xs: 30, md: 42 } }}>
          일하면서 자라는 시간,
          <br />
          EduHub에서 시작하세요
        </Typography>
        <Typography sx={{ mt: 2, color: 'rgba(224,231,255,0.85)', fontSize: { xs: 15, md: 17 }, lineHeight: 1.7 }}>
          개발·데이터·리더십까지, 사내 전문가가 만든 교육과정을 한곳에서 찾고 신청하세요.
        </Typography>
      </Box>
    </Box>
  );
}

/** 상단 탭. 경로의 첫 부분으로 고른다 */
function NavTabs() {
  const { user, isAdmin } = useAuth();
  const { pathname } = useLocation();
  // 보이지 않는 탭을 고르면 MUI가 경고하므로, 로그인·권한에 따라 있는 탭만 고른다
  const value =
    user && pathname.startsWith('/my')
      ? '/my/enrollments'
      : isAdmin && pathname.startsWith('/admin')
        ? '/admin/courses'
        : pathname.startsWith('/courses')
          ? '/courses'
          : false;
  return (
    <Tabs value={value} sx={{ alignSelf: 'stretch', '& .MuiTab-root': { minHeight: { xs: 60, md: 64 } } }}>
      <Tab label="교육과정" value="/courses" component={RouterLink} to="/courses" />
      {user && <Tab label="내 신청 내역" value="/my/enrollments" component={RouterLink} to="/my/enrollments" />}
      {isAdmin && <Tab label="과정 관리" value="/admin/courses" component={RouterLink} to="/admin/courses" />}
    </Tabs>
  );
}

/** 오른쪽 사용자 영역: 로그인했으면 이름·역할·로그아웃, 아니면 로그인 버튼 */
function UserMenu() {
  const { user, isAdmin, logout } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  if (!user) {
    return location.pathname === '/login' ? null : (
      <Button component={RouterLink} to="/login" state={{ from: location }} variant="contained" size="small">
        로그인
      </Button>
    );
  }
  return (
    <Stack direction="row" spacing={1.25} sx={{ alignItems: 'center' }}>
      <Box sx={{ textAlign: 'right', display: { xs: 'none', sm: 'block' } }}>
        <Typography variant="body2" fontWeight={600} lineHeight={1.2}>
          {user.name}
        </Typography>
        <Typography variant="caption" color="text.secondary">
          {user.employeeNo} · {isAdmin ? '관리자' : '임직원'}
        </Typography>
      </Box>
      <Avatar sx={{ width: 34, height: 34, bgcolor: 'primary.light', color: 'primary.main', fontSize: 14, fontWeight: 700 }}>
        {user.name?.slice(0, 1)}
      </Avatar>
      <Button
        size="small"
        color="inherit"
        onClick={() => {
          logout();
          navigate('/courses');
        }}
      >
        로그아웃
      </Button>
    </Stack>
  );
}

function CourseListRoute() {
  const navigate = useNavigate();
  return (
    <>
      <Hero />
      <CourseListPage onSelect={(id) => navigate(`/courses/${id}`)} />
    </>
  );
}

/** 상세 화면에 회차별 신청 버튼(누구나), 명단 링크(관리자)를 붙인다 */
function CourseDetailRoute() {
  const { courseId } = useParams();
  const navigate = useNavigate();
  const { isAdmin } = useAuth();
  const sessionAction: SessionAction = (session, course, reload) => (
    <Stack direction={{ xs: 'row', sm: 'column' }} spacing={1} sx={{ alignItems: { sm: 'flex-end' } }}>
      {course.status === 'OPEN' && session.status === 'OPEN' && session.id !== undefined && (
        <EnrollButton sessionId={session.id} onEnrolled={reload} />
      )}
      {isAdmin && (
        <Button component={RouterLink} to={`/admin/sessions/${session.id}/roster`} size="small">
          명단
        </Button>
      )}
    </Stack>
  );
  return <CourseDetailPage courseId={Number(courseId)} onBack={() => navigate('/courses')} sessionAction={sessionAction} />;
}

function RosterRoute() {
  const { sessionId } = useParams();
  return <RosterPage sessionId={Number(sessionId)} />;
}

/**
 * 하나의 React 앱 (5주차). 화면 전환은 React Router 경로로 한다 (D-17, D-09 대체).
 * 6주차에 로그인·레이아웃은 shell, 과정 화면은 course-mfe, 신청 화면(enrollment/)은 enrollment-mfe로 나눈다.
 */
export function App() {
  return (
    <Box sx={{ minHeight: '100vh', bgcolor: 'background.default', display: 'flex', flexDirection: 'column' }}>
      <AppBar position="sticky" color="inherit" elevation={0}>
        <Container maxWidth="lg">
          <Toolbar disableGutters sx={{ gap: 3, minHeight: { xs: 60, md: 64 } }}>
            <RouterLink to="/courses" style={{ color: 'inherit', textDecoration: 'none' }} aria-label="EduHub 처음으로">
              <Logo />
            </RouterLink>
            <NavTabs />
            <Box sx={{ flexGrow: 1 }} />
            <UserMenu />
          </Toolbar>
        </Container>
      </AppBar>

      <Container maxWidth="lg" sx={{ py: { xs: 3, md: 5 }, flexGrow: 1 }}>
        <Routes>
          <Route path="/" element={<Navigate to="/courses" replace />} />
          <Route path="/login" element={<LoginPage />} />
          <Route path="/courses" element={<CourseListRoute />} />
          <Route path="/courses/:courseId" element={<CourseDetailRoute />} />
          <Route
            path="/my/enrollments"
            element={
              <RequireAuth>
                <MyEnrollmentsPage />
              </RequireAuth>
            }
          />
          <Route
            path="/admin/courses"
            element={
              <RequireAuth admin>
                <AdminCoursePage />
              </RequireAuth>
            }
          />
          <Route
            path="/admin/sessions/:sessionId/roster"
            element={
              <RequireAuth admin>
                <RosterRoute />
              </RequireAuth>
            }
          />
          <Route path="*" element={<Navigate to="/courses" replace />} />
        </Routes>
      </Container>

      <Box component="footer" sx={{ borderTop: 1, borderColor: 'divider', bgcolor: 'background.paper' }}>
        <Container maxWidth="lg">
          <Stack
            direction={{ xs: 'column', sm: 'row' }}
            spacing={1}
            sx={{ py: 3, justifyContent: 'space-between', color: 'text.secondary' }}
          >
            <Typography variant="body2">© 2026 EduHub · 사내 교육과정 조회·수강 신청</Typography>
            <Typography variant="body2">문의: 인재개발팀</Typography>
          </Stack>
        </Container>
      </Box>
    </Box>
  );
}
