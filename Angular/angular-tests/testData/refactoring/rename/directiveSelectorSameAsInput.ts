import {Component, Directive, Input} from '@angular/core';

@Directive({
  selector: '[appHighlight]',
  standalone: true
})
export class Highlight<caret>Directive {
  @Input() appHighlight = '';
}

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [HighlightDirective],
  template: `
    <p appHighlight="yellow">Text</p>
  `
})
export class AppComponent {
}
