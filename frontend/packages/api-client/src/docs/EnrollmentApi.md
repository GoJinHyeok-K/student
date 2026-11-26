# EnrollmentApi

All URIs are relative to *http://localhost:8080*

|Method | HTTP request | Description|
|------------- | ------------- | -------------|
|[**enroll**](#enroll) | **POST** /api/v1/sessions/{sessionId}/enrollments | 회차에 수강 신청한다|

# **enroll**
> EnrollmentResponse enroll()

검사 순서: 회차 없음(404) → 종료된 회차(409 SESSION_CLOSED) → 신청 기간 지남(409 ENROLLMENT_CLOSED) → 중복 신청(409 ALREADY_ENROLLED) → 정원 마감(409 SESSION_FULL). 회차 락을 얻지 못하면 503 LOCK_TIMEOUT.

### Example

```typescript
import {
    EnrollmentApi,
    Configuration
} from './api';

const configuration = new Configuration();
const apiInstance = new EnrollmentApi(configuration);

let sessionId: number; // (default to undefined)

const { status, data } = await apiInstance.enroll(
    sessionId
);
```

### Parameters

|Name | Type | Description  | Notes|
|------------- | ------------- | ------------- | -------------|
| **sessionId** | [**number**] |  | defaults to undefined|


### Return type

**EnrollmentResponse**

### Authorization

[bearerAuth](../README.md#bearerAuth)

### HTTP request headers

 - **Content-Type**: Not defined
 - **Accept**: */*, application/problem+json


### HTTP response details
| Status code | Description | Response headers |
|-------------|-------------|------------------|
|**201** | 신청 성공 (확정) |  -  |
|**400** | 경로 값이 잘못됨 |  -  |
|**401** | 로그인하지 않았거나 토큰이 유효하지 않음 |  -  |
|**404** | 회차가 없음 |  -  |
|**409** | 신청할 수 없음 (code: SESSION_CLOSED, ENROLLMENT_CLOSED, ALREADY_ENROLLED, SESSION_FULL) |  -  |
|**503** | 요청이 몰려 회차 락을 얻지 못함 (code: LOCK_TIMEOUT) |  -  |

[[Back to top]](#) [[Back to API list]](../README.md#documentation-for-api-endpoints) [[Back to Model list]](../README.md#documentation-for-models) [[Back to README]](../README.md)

