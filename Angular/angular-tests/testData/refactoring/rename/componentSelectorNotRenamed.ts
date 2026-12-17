import {Component} from '@angular/core';

@Component({
  selector: 'app-user-profile',
  standalone: true,
  template: `<p>Profile</p>`
})
export class User<caret>Profile {
}

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [UserProfile],
  template: `
    <app-user-profile></app-user-profile>
  `
})
export class AppComponent {
}
