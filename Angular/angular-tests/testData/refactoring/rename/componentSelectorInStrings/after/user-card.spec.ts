import {By} from '@angular/platform-browser';
import {UserCard} from './user-card';

// The test of <app-user-card>.
describe('UserCard', () => {
  it('renders', () => {
    const element = By.css('app-user-card');
    const list = By.css('app-user-profile-list');
  });
});
