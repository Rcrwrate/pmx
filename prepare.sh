vsfix
echo "" >> /etc/profile
echo "alias s='./gradlew spotlessApply --offline'" >> /etc/profile
echo "alias b='./gradlew build'" >> /etc/profile
echo "alias run='./gradlew runServer25'" >> /etc/profile

mv /tmp/repo/.gradle ./.gradle
mkdir -p ./build
mv /tmp/repo/build/* ./build
mkdir -p ./run/natives
mv /tmp/repo/run/natives/* ./run/natives
