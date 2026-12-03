/** 신청 상태 표시 (FR-07, FR-08) */
export const ENROLLMENT_STATUS: Record<string, { label: string; color: 'success' | 'warning' | 'default' | 'info' }> = {
  CONFIRMED: { label: '확정', color: 'success' },
  WAITING: { label: '대기', color: 'warning' },
  CANCELLED: { label: '취소', color: 'default' },
  COMPLETED: { label: '수료', color: 'info' },
};

export function enrollmentStatusLabel(status?: string, waitingNo?: number) {
  if (status === 'WAITING' && waitingNo) return `대기 ${waitingNo}번`;
  return ENROLLMENT_STATUS[status ?? '']?.label ?? status ?? '-';
}
