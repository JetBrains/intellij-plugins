import {Pipe, PipeTransform} from '@angular/core';

@Pipe({
  name: 'da<caret>teFormat'
})
export class DateFormatPipe implements PipeTransform {
  transform(value: unknown): unknown {
    return value;
  }
}
