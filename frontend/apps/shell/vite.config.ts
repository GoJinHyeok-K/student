import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';
import { federation } from '@module-federation/vite';
import { apiProxy, mfShared } from '../../mf-shared';

// shell (host, 6주차). 업무 화면은 remote 두 개에서 실행 중에 불러온다.
// remote 주소는 환경 변수로 바꿀 수 있다 (배포 빌드는 같은 주소 아래 경로를 쓴다)
const courseMfeEntry = process.env.COURSE_MFE_ENTRY ?? 'http://localhost:3001/remoteEntry.js';
const enrollmentMfeEntry = process.env.ENROLLMENT_MFE_ENTRY ?? 'http://localhost:3002/remoteEntry.js';

export default defineConfig({
  server: { port: 3000, strictPort: true, proxy: apiProxy },
  preview: { port: 3000, strictPort: true, proxy: apiProxy },
  plugins: [
    react(),
    federation({
      name: 'shell',
      remotes: {
        courseMfe: { type: 'module', name: 'courseMfe', entry: courseMfeEntry },
        enrollmentMfe: { type: 'module', name: 'enrollmentMfe', entry: enrollmentMfeEntry },
      },
      shared: mfShared,
      dts: false,
    }),
  ],
});
