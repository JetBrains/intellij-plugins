import {By} from '@angular/platform-browser';
import {UserProfile} from './user-profile';

// The test of <app-user-profile>.
describe('UserProfile', () => {
  it('renders', () => {
    const element = By.css('app-user-profile');
    const list = By.css('app-user-profile-list');
  });
});
