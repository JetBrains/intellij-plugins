import {Component, Input, input} from "@angular/core";
import {MixedUnion, MyUnion} from "./types";

type LocalUnion = "a" | "b";

@Component({
  selector: 'app-foo',
  template: '',
})
export class Foo {
  public readonly someProperty = input<MyUnion>()
  public readonly localProperty = input<LocalUnion>()
  public readonly requiredProperty = input.required<MyUnion>()
  public readonly mixedProperty = input<MixedUnion>()
  public readonly objectProperty = input<{ foo: MyUnion }>()
  @Input() decoratorProperty: MyUnion;
}
