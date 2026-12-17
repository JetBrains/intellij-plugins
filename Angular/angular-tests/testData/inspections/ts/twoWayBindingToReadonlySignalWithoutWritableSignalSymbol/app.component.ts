import {Component, EventEmitter, Input, Output} from "@angular/core";
import {computed, signal} from "./signals";

@Component({
  selector: "app-annotation",
  template: "",
})
export class AnnotationComponent {
  @Input() value: any;
  @Output() valueChange = new EventEmitter<any>();
}

@Component({
  selector: "app-root",
  imports: [AnnotationComponent],
  template: `
    <app-annotation [(value)]="count"/>
    <app-annotation [(value)]="<error descr="Attempt to assign to const or readonly variable">plain</error>"/>
    <app-annotation [(value)]="<error descr="Attempt to assign to const or readonly variable">doubled</error>"/>
  `,
})
export class AppComponent {
  readonly count = signal(0);
  readonly plain = 0;
  readonly doubled = computed(() => this.count() * 2);
}
