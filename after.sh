wget https://cnb.cool/Cool_Sapphire/file/-/lfs/5384d9e1e6f8b155bb96ebb36e762e2a84cb0bf48a52d86a429f253d8370bbdd?name=jbrsdk_jcef-25.0.2-linux-x64-b300.57.tar.gz -O jbrsdk_jcef-25.0.2-linux-x64-b300.57.tar.gz

tar -zxvf jbrsdk_jcef-25.0.2-linux-x64-b300.57.tar.gz
mkdir -p /usr/lib/jvm/jbr25/
mv jbrsdk_jcef-25.0.2-linux-x64-b300.57/* /usr/lib/jvm/jbr25/
rm -rf /workspace/jbrsdk_jcef-25.0.2-linux-x64-b300.57/
rm -rf /workspace/jbrsdk_jcef-25.0.2-linux-x64-b300.57.tar.gz

/root/.vscode-server/bin/$VSCODE_COMMIT_ID/bin/code-server --server-data-dir /root/.vscode-server --telemetry-level all \
    --install-extension vscjava.vscode-gradle \
    --install-extension vscjava.vscode-java-pack 
    # --install-extension georgewfraser.vscode-javac