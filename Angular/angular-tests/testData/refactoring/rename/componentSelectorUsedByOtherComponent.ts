import {Component} from '@angular/core';

@Component({selector: 'app-user-card', standalone: true, template: ''})
export class OtherCard {
}

@Component({selector: 'app-user-profile', standalone: true, template: ''})
export class User<caret>Profile {
}

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [UserProfile, OtherCard],
  template: `
    <app-user-profile></app-user-profile>
    <app-user-card></app-user-card>
  `
})
export class AppComponent {
}
