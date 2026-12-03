#!/usr/bin/env node
// EduHub 전용 MCP 서버 (5회차 7-4). 범용 SQL 대신 "정해진 질문"만 답한다.
// - SQL은 코드에 고정하고 값만 바인딩한다 (인젝션·무거운 쿼리 차단)
// - 개발 DB를 읽기 전용 계정(EDUHUB_DB_READONLY_URL)으로, 읽기 전용 트랜잭션에서만 조회한다
// - stdout은 MCP 메시지 전용이다. 로그는 stderr(console.error)로만 쓴다
import { McpServer } from '@modelcontextprotocol/sdk/server/mcp.js';
import { StdioServerTransport } from '@modelcontextprotocol/sdk/server/stdio.js';
import pg from 'pg';
import { z } from 'zod';

const url = process.env.EDUHUB_DB_READONLY_URL;
if (!url) {
  console.error('EDUHUB_DB_READONLY_URL이 없습니다. 읽기 전용 계정 주소를 환경 변수로 설정하세요.');
  process.exit(1);
}
const pool = new pg.Pool({ connectionString: url, max: 2, statement_timeout: 3000 });

/** 읽기 전용 트랜잭션에서 고정 SQL 하나를 실행한다 */
async function readOnly(sql, params) {
  const client = await pool.connect();
  try {
    await client.query('BEGIN READ ONLY');
    const result = await client.query(sql, params);
    await client.query('COMMIT');
    return result.rows;
  } catch (e) {
    await client.query('ROLLBACK').catch(() => {});
    throw e;
  } finally {
    client.release();
  }
}

const text = (value) => ({ content: [{ type: 'text', text: JSON.stringify(value) }] });
const fail = (message) => ({ isError: true, content: [{ type: 'text', text: message }] });

const server = new McpServer({ name: 'eduhub-tools', version: '1.0.0' });

server.registerTool(
  'get_session_status',
  {
    description:
      '교육 회차 하나의 현황(과정명, 시작일, 장소, 정원, 확정·대기·취소·수료 인원, 남은 자리)을 조회한다. 회차 ID를 알 때 사용. 읽기 전용.',
    inputSchema: { sessionId: z.number().int().positive().describe('회차 ID (course_session.id)') },
    annotations: { readOnlyHint: true },
  },
  async ({ sessionId }) => {
    const rows = await readOnly(
      `select s.id as "sessionId", c.title as "courseTitle", s.start_date::text as "startDate", s.place,
              s.capacity, s.status, s.capacity - s.confirmed_count as "remainingSeats",
              count(*) filter (where e.status = 'CONFIRMED')::int as confirmed,
              count(*) filter (where e.status = 'WAITING')::int as waiting,
              count(*) filter (where e.status = 'CANCELLED')::int as cancelled,
              count(*) filter (where e.status = 'COMPLETED')::int as completed
         from course_session s
         join course c on c.id = s.course_id
         left join enrollment e on e.session_id = s.id
        where s.id = $1
        group by s.id, c.title`,
      [sessionId],
    );
    return rows.length ? text(rows[0]) : fail(`회차 ${sessionId}이(가) 없습니다.`);
  },
);

server.registerTool(
  'find_enrollments_by_employee',
  {
    description:
      '사번으로 한 사원의 수강 신청 내역을 최근 신청순으로 조회한다(과정명, 시작일, 상태). 특정 사원의 신청을 확인할 때 사용. 최대 20건. 읽기 전용.',
    inputSchema: {
      employeeNo: z.string().regex(/^[A-Z][0-9]{4}$/).describe('사번 (예: E1001)'),
      limit: z.number().int().min(1).max(20).default(10).describe('최대 건수 (기본 10)'),
    },
    annotations: { readOnlyHint: true },
  },
  async ({ employeeNo, limit }) => {
    const rows = await readOnly(
      `select en.id as "enrollmentId", c.title as "courseTitle", s.start_date::text as "startDate",
              en.status, en.enrolled_at as "enrolledAt"
         from employee m
         join enrollment en on en.employee_id = m.id
         join course_session s on s.id = en.session_id
         join course c on c.id = s.course_id
        where m.employee_no = $1
        order by en.enrolled_at desc, en.id desc
        limit $2`,
      [employeeNo, limit],
    );
    return text({ employeeNo, count: rows.length, enrollments: rows });
  },
);

await server.connect(new StdioServerTransport());
console.error('eduhub-tools 시작 (읽기 전용)');
