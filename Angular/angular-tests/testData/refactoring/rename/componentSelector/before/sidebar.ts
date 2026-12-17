import {Component} from '@angular/core';
import {UserProfile} from './user-profile';

@Component({
  selector: 'app-sidebar',
  standalone: true,
  imports: [UserProfile],
  template: `
    <app-user-profile></app-user-profile>
  `
})
export class Sidebar {
}
