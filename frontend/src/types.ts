export type Role = 'USER' | 'ADMIN';
export type Difficulty = 'EASY' | 'MEDIUM' | 'HARD';
export type Status =
  | 'PENDING'
  | 'ACCEPTED'
  | 'WRONG_ANSWER'
  | 'TIME_LIMIT_EXCEEDED'
  | 'MEMORY_LIMIT_EXCEEDED'
  | 'RUNTIME_ERROR'
  | 'COMPILATION_ERROR';

export interface User {
  id: number;
  username: string;
  email: string;
  role: Role;
  createdAt: string;
}

export interface AuthResponse {
  token: string;
  expiresAt: string;
  user: User;
}

export interface Page<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface ProblemListItem {
  id: number;
  slug: string;
  title: string;
  difficulty: Difficulty;
  category: string;
  acceptanceRate: number;
  solved: boolean;
}

export interface Example {
  input: string;
  output: string;
  explanation: string | null;
}

export interface ProblemDetail {
  id: number;
  slug: string;
  title: string;
  description: string;
  difficulty: Difficulty;
  category: string;
  constraints: string | null;
  inputFormat: string | null;
  outputFormat: string | null;
  starterCode: string;
  /** language id -> starter code */
  starterCodes: Record<string, string>;
  timeLimitMs: number;
  memoryLimitMb: number;
  submissionCount: number;
  acceptedCount: number;
  acceptanceRate: number;
  examples: Example[];
  solved: boolean;
}

export interface TestCase {
  id?: number;
  input: string;
  expectedOutput: string;
  sample: boolean;
  explanation: string | null;
  orderIndex?: number;
}

export interface AdminProblem {
  problem: ProblemDetail;
  testCases: TestCase[];
}

export interface RunCaseResult {
  input: string;
  expected: string | null;
  actual: string | null;
  passed: boolean;
  status: Status;
  timeMs: number;
  error: string | null;
}

export interface RunResponse {
  status: Status;
  compileError: string | null;
  runtime: number;
  memory: number;
  cases: RunCaseResult[];
}

export interface SubmissionSummary {
  id: number;
  problemId: number;
  problemSlug: string;
  problemTitle: string;
  language: string;
  status: Status;
  runtime: number | null;
  memory: number | null;
  passedTests: number | null;
  totalTests: number | null;
  submittedAt: string;
}

export interface SubmissionDetail extends SubmissionSummary {
  errorMessage: string | null;
  failedInput: string | null;
  failedExpected: string | null;
  failedActual: string | null;
  code: string;
}

export interface Progress {
  name: string;
  solved: number;
  total: number;
}

export interface Dashboard {
  username: string;
  solvedCount: number;
  totalProblems: number;
  totalSubmissions: number;
  acceptedSubmissions: number;
  acceptanceRate: number;
  byDifficulty: Progress[];
  byCategory: Progress[];
  currentStreak: number;
  longestStreak: number;
  activity: Record<string, number>;
  recentSubmissions: SubmissionSummary[];
}

export interface ApiError {
  status: number;
  message: string;
  fieldErrors?: Record<string, string>;
}

export interface Room {
  code: string;
  title: string;
  problemId: number | null;
  problemSlug: string | null;
  problemTitle: string | null;
  ownerUsername: string;
  content: string;
  language: string;
  createdAt: string;
  updatedAt: string;
}

export interface LanguageInfo {
  id: string;
  label: string;
  timeFactor: number;
  template: string;
}
