import {Component, Directive, Input} from '@angular/core';

@Directive({
  selector: '[appHighlight]',
  standalone: true
})
export class EmphasisDirective {
  @Input() appHighlight = '';
}

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [EmphasisDirective],
  template: `
    <p appHighlight="yellow">Text</p>
  `
})
export class AppComponent {
}
