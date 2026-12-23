export interface UtteranceDto {
  orderIndex: number;
  audioUrl: string;
  start: number;
  end: number;
  target: boolean;
}

export interface SessionItem {
  fragmentId: number;
  sourceTitle: string | null;
  season: number | null;
  episode: number | null;
  utterances: UtteranceDto[];
}

export interface TokenResponse {
  token: string;
  role: 'ADMIN' | 'ASSESSOR';
  onboarded: boolean;
  trusted: boolean;
}

export interface AnnotationResult {
  annotationId: number;
  countedInScore: boolean;
  contribution: number;
  trusted: boolean;
}

export interface FragmentRow {
  id: number;
  source: string | null;
  season: number | null;
  episode: number | null;
  status: string;
  goldStandard: boolean;
  annotationsCount: number;
  weightedScore: string;
}
