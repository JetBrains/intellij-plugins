import {Component} from "@angular/core";
import {Foo} from "./foo.component";

@Component({
  selector: 'app-root',
  imports: [Foo],
  templateUrl: './app.component.html',
})
export class AppComponent {
}
