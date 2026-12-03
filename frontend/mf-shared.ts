/**
 * Module Federation 공유 의존성 (6주차, 경계 ①·⑤). shell과 모든 remote가 이 파일 하나를 쓴다.
 * singleton: 페이지 전체에 한 벌만 로드한다. 두 벌이면 Hook 오류, 라우터 오류, 화면마다 다른 테마가 생긴다.
 */
export const mfShared = {
  react: { singleton: true, requiredVersion: '^18.3.1' },
  'react-dom': { singleton: true, requiredVersion: '^18.3.1' },
  'react-router-dom': { singleton: true, requiredVersion: '^6.30.6' }, // 라우터 상태를 shell과 remote가 함께 쓴다
  '@mui/material': { singleton: true, requiredVersion: '^6.1.10' },
  '@emotion/react': { singleton: true, requiredVersion: '^11.13.5' },
  '@eduhub/api-client': { singleton: true }, // 토큰 처리(http 인터셉터)와 API 인스턴스를 한 벌만
};

/** 개발 서버·미리보기 공통: /api 요청은 백엔드로 (같은 origin이 되어 CORS가 필요 없다, D-08) */
export const apiProxy = { '/api': 'http://localhost:8080' };
