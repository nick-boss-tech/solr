#!/usr/bin/env python3
"""Exercise the experimental CoreAdmin policy toggle on synthetic standalone cores.

Runs only on the designated Linux fixture host. It extracts the checksum-pinned
test distribution into a unique private directory and uses loopback exclusively.
"""
import hashlib
import json
import os
from pathlib import Path
import random
import shutil
import signal
import socket
import subprocess
import tarfile
import tempfile
import time
from urllib.parse import urlencode
from urllib.request import ProxyHandler, build_opener
import uuid

ARCHIVE = Path('/tmp/solr-upgrade-recovery-fa547e73/solr/packaging/build/distributions/solr-10.2.0-SNAPSHOT-slim.tgz')
SHA = '660b69f51e62f08a1741745d879010d31e8c3730a56d01bcf44816851dcf3e4a'
JAVA = '/usr/lib/jvm/java-21-openjdk'
opener = build_opener(ProxyHandler({}))


def digest(path):
    h = hashlib.sha256()
    with path.open('rb') as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b''):
            h.update(chunk)
    return h.hexdigest()


def main():
    if socket.gethostname().split('.')[0] != 'iebdev22':
        raise RuntimeError('wrong fixture host')
    if digest(ARCHIVE) != SHA:
        raise RuntimeError('distribution checksum mismatch')
    root = Path(tempfile.mkdtemp(prefix='solr-policy-fixture-', dir='/tmp'))
    root.chmod(0o700)
    print('fixture_root=' + str(root), flush=True)
    # Only the previously verified, digest-pinned archive is extracted.
    with tarfile.open(ARCHIVE, 'r:gz') as archive:
        archive.extractall(root, filter='data')
    candidates = list(root.glob('solr-10.2.0-SNAPSHOT*'))
    if len(candidates) != 1 or not (candidates[0] / 'bin/solr').is_file():
        raise RuntimeError('unexpected archive layout')
    dist = candidates[0]
    home = root / 'home'
    home.mkdir()
    shutil.copy2(dist / 'server/solr/solr.xml', home / 'solr.xml')
    suffix = uuid.uuid4().hex[:12]
    plain, configured = 'plain' + suffix, 'configured' + suffix
    for name in (plain, configured):
        core = home / name
        core.mkdir()
        shutil.copytree(dist / 'server/solr/configsets/_default/conf', core / 'conf')
        (core / 'core.properties').write_text('name=' + name + '\n', encoding='utf-8')
    config = home / configured / 'conf/solrconfig.xml'
    xml = config.read_text(encoding='utf-8')
    marker = '<indexConfig>'
    if xml.count(marker) != 1:
        raise RuntimeError('unexpected config template')
    xml = xml.replace(marker, marker + '\n    <mergePolicyFactory class="org.apache.solr.index.LatestVersionMergePolicyFactory"/>', 1)
    config.write_text(xml, encoding='utf-8')
    for name in ('logs', 'pid', 'user'):
        (root / name).mkdir()
    include = root / 'empty.in.sh'
    include.write_text('', encoding='utf-8')
    port = None
    for _ in range(50):
        candidate = random.SystemRandom().randrange(20000, 40000)
        probes = []
        try:
            for probe_port in (candidate, candidate - 1000, candidate + 10000):
                sock = socket.socket()
                probes.append(sock)
                sock.bind(('127.0.0.1', probe_port))
            port = candidate
            break
        except OSError:
            pass
        finally:
            for sock in probes:
                sock.close()
    if port is None:
        raise RuntimeError('no available fixture port set')
    env = {'PATH': '/usr/bin:/bin', 'HOME': str(root / 'user'), 'JAVA_HOME': JAVA,
           'SOLR_INCLUDE': str(include), 'SOLR_PID_DIR': str(root / 'pid'),
           'SOLR_LOGS_DIR': str(root / 'logs'), 'SOLR_JAVA_MEM': '-Xms256m -Xmx768m',
           'SOLR_OPTS': '-Dsolr.host.bind=127.0.0.1', 'LC_ALL': 'C'}
    logpath = root / 'server-output.log'
    process = None
    result = {'archive_sha256': SHA, 'port': port, 'cases': {}, 'toggle_responses': []}

    def api(path, params):
        url = 'http://127.0.0.1:' + str(port) + '/solr/' + path + '?' + urlencode(params)
        with opener.open(url, timeout=5) as response:
            raw = response.read(524289)
        if len(raw) > 524288:
            raise RuntimeError('fixture response exceeded 512 KiB')
        payload = json.loads(raw)
        if payload.get('responseHeader', {}).get('status') != 0:
            raise RuntimeError('unexpected Solr response: ' + str(payload))
        return payload

    def policy(core):
        data = api(core + '/admin/segments', {'coreInfo': 'true', 'wt': 'json'})
        return data['info']['core']['indexWriterConfig']['mergePolicy']

    def toggle(core, mode):
        response = api('admin/cores', {'action': 'UPGRADEINDEX', 'core': core,
                                       'latestVersionMergePolicy': mode, 'wt': 'json'})
        result['toggle_responses'].append({'core': 'plain' if core == plain else 'configured',
                                           'mode': mode, 'response': response})
        return response

    try:
        with logpath.open('wb') as log:
            process = subprocess.Popen([str(dist / 'bin/solr'), 'start', '--user-managed', '-f', '-p', str(port),
                                        '--solr-home', str(home), '--host', '127.0.0.1'], env=env,
                                       stdout=log, stderr=subprocess.STDOUT, start_new_session=True)
            deadline = time.monotonic() + 90
            while True:
                if process.poll() is not None:
                    raise RuntimeError('fixture server exited during startup')
                try:
                    status = api('admin/cores', {'action': 'STATUS', 'wt': 'json'})
                    if plain in status.get('status', {}) and configured in status.get('status', {}):
                        break
                except (OSError, ValueError, KeyError):
                    pass
                if time.monotonic() > deadline:
                    raise TimeoutError('fixture cores not ready')
                time.sleep(1)
            initial = policy(plain)
            result['plain_initial_policy'] = initial
            assert 'LatestVersionMergePolicy' not in initial, initial
            assert toggle(plain, 'disable')['latestVersionMergePolicyEnabled'] is False
            assert policy(plain) == initial
            assert toggle(plain, 'enable')['latestVersionMergePolicyEnabled'] is True
            enabled_policy = policy(plain)
            assert 'InstalledLatestVersionMergePolicy' in enabled_policy
            result['plain_enabled_policy'] = enabled_policy
            assert toggle(plain, 'enable')['latestVersionMergePolicyEnabled'] is True
            assert toggle(plain, 'disable')['latestVersionMergePolicyEnabled'] is False
            assert policy(plain) == initial
            result['plain_final_policy'] = policy(plain)
            assert toggle(plain, 'disable')['latestVersionMergePolicyEnabled'] is False
            assert policy(plain) == initial
            result['cases']['temporary_policy'] = 'pass: install, repeated enable, unwrap, repeated disable'
            initial_configured = policy(configured)
            result['configured_initial_policy'] = initial_configured
            assert 'LatestVersionMergePolicy' in initial_configured, initial_configured
            assert 'InstalledLatestVersionMergePolicy' not in initial_configured
            assert toggle(configured, 'enable')['latestVersionMergePolicyEnabled'] is True
            assert toggle(configured, 'disable')['latestVersionMergePolicyEnabled'] is True
            assert policy(configured) == initial_configured
            result['configured_final_policy'] = policy(configured)
            result['cases']['configured_policy'] = 'pass: enable and disable preserve configured policy'
    finally:
        if process is not None and process.poll() is None:
            os.killpg(process.pid, signal.SIGTERM)
            try:
                process.wait(timeout=20)
            except subprocess.TimeoutExpired:
                os.killpg(process.pid, signal.SIGKILL)
                process.wait(timeout=10)
    result['server_exit'] = process.returncode
    result['status'] = 'pass'
    (root / 'result.json').write_text(json.dumps(result, indent=2) + '\n', encoding='utf-8')
    print(json.dumps(result, sort_keys=True), flush=True)


if __name__ == '__main__':
    main()
