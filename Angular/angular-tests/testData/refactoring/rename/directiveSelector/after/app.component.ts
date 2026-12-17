import {Component} from '@angular/core';
import {EmphasisDirective} from './emphasis.directive';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [EmphasisDirective],
  template: `
    <p appEmphasis>Text</p>
  `
})
export class AppComponent {
}
