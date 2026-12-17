import {Component} from '@angular/core';

@Component({
  selector: 'app-user-profile',
  standalone: true,
  template: `<p>Profile</p>`
})
export class UserCard {
}

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [UserCard],
  template: `
    <app-user-profile></app-user-profile>
  `
})
export class AppComponent {
}
