<script setup>
import Source from "./Source.vue";
import FooBar from "./Foo.vue";
</script>
<template>
    <div><foo-bar/>
      <source :title="'copy-paste!'" :foo/>
    </div>
</template>