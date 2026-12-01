import { TestBed } from '@angular/core/testing';
import { StoryTrailer } from './story-trailer.component';

describe('StoryTrailer', () => {
  function setup() {
    const fixture = TestBed.createComponent(StoryTrailer);
    fixture.detectChanges();
    return fixture;
  }

  it('생성 순서를 화면에 적는다', () => {
    const text = setup().nativeElement.textContent as string;
    for (const label of ['Story Bible', 'Outline', '챕터', '검토', '완성']) {
      expect(text).toContain(label);
    }
    expect(text).toContain('사람이 읽고 승인합니다');
  });

  it('다시 보기를 누르면 재생 순번이 바뀐다', () => {
    const fixture = setup();
    const reel = () => fixture.nativeElement.querySelector('.reel') as HTMLElement;
    expect(reel().dataset['run']).toBe('0');
    (fixture.nativeElement.querySelector('[data-testid="replay"]') as HTMLButtonElement).click();
    fixture.detectChanges();
    expect(reel().dataset['run']).toBe('1');
    expect(fixture.nativeElement.textContent).toContain('일시정지');
  });
});
