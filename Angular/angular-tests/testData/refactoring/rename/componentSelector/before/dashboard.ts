import {Component} from '@angular/core';
import {UserProfile} from './user-profile';

@Component({
  selector: 'app-dashboard',
  standalone: true,
  imports: [UserProfile],
  templateUrl: './dashboard.html',
  styleUrl: './dashboard.css'
})
export class Dashboard {
}
