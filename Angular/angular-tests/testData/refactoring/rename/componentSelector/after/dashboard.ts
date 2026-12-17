import {Component} from '@angular/core';
import {UserCard} from './user-card';

@Component({
  selector: 'app-dashboard',
  standalone: true,
  imports: [UserCard],
  templateUrl: './dashboard.html',
  styleUrl: './dashboard.css'
})
export class Dashboard {
}
