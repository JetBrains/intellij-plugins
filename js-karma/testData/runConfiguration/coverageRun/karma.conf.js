module.exports = config => {
  config.set({
    basePath: '',
    frameworks: ['jasmine'],
    files: ['./src/*.js'],
    preprocessors: {'./src/sum.js': ['coverage']},
    reporters: ['progress', 'coverage'],
    port: 9876,
    colors: true,
    autoWatch: false,
    browsers: ['ChromeHeadless'],
    singleRun: true,
  })
}
