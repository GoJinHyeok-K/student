# EnrollmentAdminApi

All URIs are relative to *http://localhost:8080*

|Method | HTTP request | Description|
|------------- | ------------- | -------------|
|[**completeEnrollments**](#completeenrollments) | **POST** /api/admin/sessions/{sessionId}/completions | 확정자를 수료 처리한다|
|[**getRoster**](#getroster) | **GET** /api/admin/sessions/{sessionId}/roster | 회차 명단을 조회한다|

# **completeEnrollments**
> CompletionResult completeEnrollments(completionRequest)

확정(CONFIRMED)만 수료(COMPLETED)로 바꾼다. 대기·취소·이미 수료·신청 없음은 처리하지 않고 failed에 사유를 담는다 (일부만 처리돼도 200). 회차 시작일 전이면 409 SESSION_NOT_STARTED.

### Example

```typescript
import {
    EnrollmentAdminApi,
    Configuration,
    CompletionRequest
} from './api';

const configuration = new Configuration();
const apiInstance = new EnrollmentAdminApi(configuration);

let sessionId: number; // (default to undefined)
let completionRequest: CompletionRequest; //

const { status, data } = await apiInstance.completeEnrollments(
    sessionId,
    completionRequest
);
```

### Parameters

|Name | Type | Description  | Notes|
|------------- | ------------- | ------------- | -------------|
| **completionRequest** | **CompletionRequest**|  | |
| **sessionId** | [**number**] |  | defaults to undefined|


### Return type

**CompletionResult**

### Authorization

[bearerAuth](../README.md#bearerAuth)

### HTTP request headers

 - **Content-Type**: application/json
 - **Accept**: */*, application/problem+json


### HTTP response details
| Status code | Description | Response headers |
|-------------|-------------|------------------|
|**200** | 처리 결과 |  -  |
|**400** | employeeIds가 비어 있음 |  -  |
|**409** | 회차 시작일 전 (code: SESSION_NOT_STARTED) |  -  |
|**401** | 로그인하지 않았거나 토큰이 유효하지 않음 |  -  |
|**403** | 관리자(ADMIN)가 아님 |  -  |
|**404** | 회차가 없음 |  -  |

[[Back to top]](#) [[Back to API list]](../README.md#documentation-for-api-endpoints) [[Back to Model list]](../README.md#documentation-for-models) [[Back to README]](../README.md)

# **getRoster**
> RosterResponse getRoster()

확정자(수료 포함, 신청순)와 대기자(대기 순번 순)를 사번·이름과 함께 준다.

### Example

```typescript
import {
    EnrollmentAdminApi,
    Configuration
} from './api';

const configuration = new Configuration();
const apiInstance = new EnrollmentAdminApi(configuration);

let sessionId: number; // (default to undefined)

const { status, data } = await apiInstance.getRoster(
    sessionId
);
```

### Parameters

|Name | Type | Description  | Notes|
|------------- | ------------- | ------------- | -------------|
| **sessionId** | [**number**] |  | defaults to undefined|


### Return type

**RosterResponse**

### Authorization

[bearerAuth](../README.md#bearerAuth)

### HTTP request headers

 - **Content-Type**: Not defined
 - **Accept**: application/problem+json, */*


### HTTP response details
| Status code | Description | Response headers |
|-------------|-------------|------------------|
|**401** | 로그인하지 않았거나 토큰이 유효하지 않음 |  -  |
|**403** | 관리자(ADMIN)가 아님 |  -  |
|**404** | 회차가 없음 |  -  |
|**200** | 명단 |  -  |

[[Back to top]](#) [[Back to API list]](../README.md#documentation-for-api-endpoints) [[Back to Model list]](../README.md#documentation-for-models) [[Back to README]](../README.md)

