module.exports = {
  preset: '@react-native/jest-preset',
  // Redux's packages ship ES modules under the `react-native` condition: let Babel read them.
  transformIgnorePatterns: [
    'node_modules/(?!((jest-)?react-native|@react-native(-community)?|@reduxjs|immer|redux|reselect|react-redux)/)',
  ],
};
