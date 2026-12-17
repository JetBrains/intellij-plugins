import {Component} from "@angular/core"

function customDecorator() {
    return function (ignored) {
    }
}

@customDecorator()
@Component({
    selector: 'new-name',
    templateUrl: './new-name.component.html',
    styleUrls: ['./new-name.component.css']
})
export class NewNameComponent {
}
