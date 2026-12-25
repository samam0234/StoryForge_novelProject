import { Injectable, computed, inject, signal } from '@angular/core';
import { forkJoin } from 'rxjs';
import { StoryforgeApi } from '../../core/api/storyforge-api.service';
import { Project, ProjectStatus, ProjectStatusInfo } from '../../core/models/models';

/**
 * 프로젝트 화면(ProjectShellPage)과 하위 화면이 공유하는 상태.
 * 상태 전이 판단은 백엔드가 하고, 여기서는 받은 상태를 보여주기만 합니다.
 * 연결: ProjectShellPage가 만들고 불러옴(load) → Bible·Outline·챕터·활동·게시·원본 비교·설정 탭이 읽음
 * 프로젝트 화면마다 새로 만들어지므로 다른 프로젝트의 상태와 섞이지 않습니다.
 */
@Injectable()
export class ProjectContext {
  private readonly api = inject(StoryforgeApi);

  readonly project = signal<Project | null>(null);
  readonly statusInfo = signal<ProjectStatusInfo | null>(null);
  readonly status = computed<ProjectStatus | null>(() => this.statusInfo()?.status ?? null);
  readonly projectId = computed(() => this.project()?.id ?? null);

  /** 프로젝트 정보와 파이프라인 상태를 함께 읽습니다. */
  load(id: number): void {
    forkJoin([this.api.getProject(id), this.api.getStatus(id)]).subscribe(([project, status]) => {
      this.project.set(project);
      this.statusInfo.set(status);
    });
  }

  /** 생성·확정·승인 뒤 서버의 새 상태를 받아 옵니다. */
  refresh(): void {
    const id = this.projectId();
    if (id != null) this.load(id);
  }

  /** 현재 상태가 주어진 것 중 하나인지 확인합니다. 각 탭이 편집·생성 버튼을 보일지 정할 때 씁니다. */
  is(...statuses: ProjectStatus[]): boolean {
    const s = this.status();
    return s != null && statuses.includes(s);
  }
}
