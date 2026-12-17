import {Component} from '@angular/core';
import {UserCard} from './user-card';

@Component({
  selector: 'app-sidebar',
  standalone: true,
  imports: [UserCard],
  template: `
    <app-user-card></app-user-card>
  `
})
export class Sidebar {
}
