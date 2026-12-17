import {Component, Input, model, Output, EventEmitter, signal} from "@angular/core";

@Component({
  selector: "app-model",
  template: "",
})
export class ModelComponent {
  value = model(0);
}

@Component({
  selector: "app-annotation",
  template: "",
})
export class AnnotationComponent {
  @Input() value!: number;
  @Output() valueChange = new EventEmitter<number>();
}

@Component({
  selector: "app-root",
  imports: [ModelComponent, AnnotationComponent],
  template: `
    <app-model [(value)]="count"/>
    <app-annotation [(value)]="count"/>
  `,
})
export class AppComponent {
  readonly count = signal(0);
}
