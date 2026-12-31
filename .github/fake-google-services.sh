#!/bin/sh
# The real google-services.json is not in git. The tests never contact Firebase, so placeholder values are enough to build.
[ -f app/google-services.json ] || cat > app/google-services.json <<'JSON'
{
  "project_info": { "project_number": "000000000000", "project_id": "tests-only", "storage_bucket": "tests-only.appspot.com" },
  "client": [{
    "client_info": {
      "mobilesdk_app_id": "1:000000000000:android:0000000000000000000000",
      "android_client_info": { "package_name": "com.nerdants.financetracker" }
    },
    "oauth_client": [],
    "api_key": [{ "current_key": "placeholder-for-tests" }],
    "services": { "appinvite_service": { "other_platform_oauth_client": [] } }
  }],
  "configuration_version": "1"
}
JSON
