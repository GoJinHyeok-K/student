import { Configuration } from '@eduhub/api-client';

// basePath '': 개발 서버 프록시(vite.config.ts)가 /api 요청을 백엔드로 넘긴다 (D-08)
export const configuration = new Configuration({ basePath: '' });
