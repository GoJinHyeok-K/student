# MyEnrollmentApi

All URIs are relative to *http://localhost:8080*

|Method | HTTP request | Description|
|------------- | ------------- | -------------|
|[**getMyEnrollments**](#getmyenrollments) | **GET** /api/me/enrollments | 로그인한 사원의 신청 내역을 최근 신청순으로 조회한다|

# **getMyEnrollments**
> Array<MyEnrollmentResponse> getMyEnrollments()

과정 제목, 회차 시작일·장소, 상태, 대기 순번(대기일 때만)을 준다. 페이지 없이 전체 목록이다.

### Example

```typescript
import {
    MyEnrollmentApi,
    Configuration
} from './api';

const configuration = new Configuration();
const apiInstance = new MyEnrollmentApi(configuration);

let status: 'CONFIRMED' | 'WAITING' | 'CANCELLED' | 'COMPLETED'; //이 상태만 조회. 생략하면 전체 (optional) (default to undefined)

const { status, data } = await apiInstance.getMyEnrollments(
    status
);
```

### Parameters

|Name | Type | Description  | Notes|
|------------- | ------------- | ------------- | -------------|
| **status** | [**&#39;CONFIRMED&#39; | &#39;WAITING&#39; | &#39;CANCELLED&#39; | &#39;COMPLETED&#39;**]**Array<&#39;CONFIRMED&#39; &#124; &#39;WAITING&#39; &#124; &#39;CANCELLED&#39; &#124; &#39;COMPLETED&#39;>** | 이 상태만 조회. 생략하면 전체 | (optional) defaults to undefined|


### Return type

**Array<MyEnrollmentResponse>**

### Authorization

[bearerAuth](../README.md#bearerAuth)

### HTTP request headers

 - **Content-Type**: Not defined
 - **Accept**: */*, application/problem+json


### HTTP response details
| Status code | Description | Response headers |
|-------------|-------------|------------------|
|**200** | 내 신청 목록 (없으면 빈 배열) |  -  |
|**400** | status 값이 잘못됨 |  -  |
|**401** | 로그인하지 않았거나 토큰이 유효하지 않음 |  -  |

[[Back to top]](#) [[Back to API list]](../README.md#documentation-for-api-endpoints) [[Back to Model list]](../README.md#documentation-for-models) [[Back to README]](../README.md)

