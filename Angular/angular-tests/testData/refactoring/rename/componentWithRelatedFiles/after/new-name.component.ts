import {Component} from "@angular/core"

function customDecorator() {
    return function (ignored) {
    }
}

@customDecorator()
@Component({selector: 'new-name'})
export class NewNameComponent {
}
