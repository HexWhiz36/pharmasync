import http from 'k6/http';
import encoding from 'k6/encoding';
import { check } from 'k6';

export const options = {
  scenarios: {
    barcode_lookup: {
      executor: 'constant-vus',
      vus: 2,
      duration: '15s',
      exec: 'barcodeLookup',
    },
    five_item_checkout: {
      executor: 'constant-vus',
      vus: 2,
      duration: '15s',
      exec: 'fiveItemCheckout',
    },
  },
  thresholds: {
    'http_req_duration{scenario:barcode_lookup}': ['p(95)<50'],
    'http_req_duration{scenario:five_item_checkout}': ['p(95)<300'],
  },
};

const BASE_URL = __ENV.BRANCH_BASE_URL || 'http://localhost:8081';
const STAFF_USER = __ENV.BRANCH_STAFF_USERNAME || 'pharmacist';
const STAFF_PASS = __ENV.BRANCH_STAFF_PASSWORD || 'change_me_staff_password';
const MEDICINE_IDS = (__ENV.MEDICINE_IDS || '').split(',').filter((x) => x.length > 0);

const AUTH_HEADER = 'Basic ' + encoding.b64encode(`${STAFF_USER}:${STAFF_PASS}`);

export function barcodeLookup() {
  const res = http.post(
    `${BASE_URL}/api/v1/pos/scan`,
    JSON.stringify({ rawBarcode: 'MED-PARA-500|PARA-2026-A' }),
    {
      headers: {
        'Content-Type': 'application/json',
        Authorization: AUTH_HEADER,
      },
    }
  );
  check(res, { 'scan status 200': (r) => r.status === 200 });
}

export function fiveItemCheckout() {
  const items = [];
  for (let i = 0; i < 5; i++) {
    const medId = MEDICINE_IDS[i % MEDICINE_IDS.length];
    items.push({
      medicineId: medId,
      packTier: 'TABLET',
      quantity: 1,
      prescriberRegNo: 'BMDC-1024',
      patientName: 'QA Load Test Patient',
      prescriptionDate: '2026-12-12',
    });
  }
  const res = http.post(
    `${BASE_URL}/api/v1/pos/checkouts`,
    JSON.stringify({ items }),
    {
      headers: {
        'Content-Type': 'application/json',
        Authorization: AUTH_HEADER,
      },
    }
  );
  check(res, { 'checkout status 201': (r) => r.status === 201 });
}
