# RosterResponse


## Properties

Name | Type | Description | Notes
------------ | ------------- | ------------- | -------------
**sessionId** | **number** |  | [optional] [default to undefined]
**courseId** | **number** |  | [optional] [default to undefined]
**courseTitle** | **string** |  | [optional] [default to undefined]
**startDate** | **string** |  | [optional] [default to undefined]
**place** | **string** |  | [optional] [default to undefined]
**capacity** | **number** |  | [optional] [default to undefined]
**confirmed** | [**Array&lt;RosterEntry&gt;**](RosterEntry.md) |  | [optional] [default to undefined]
**waiting** | [**Array&lt;RosterEntry&gt;**](RosterEntry.md) |  | [optional] [default to undefined]

## Example

```typescript
import { RosterResponse } from './api';

const instance: RosterResponse = {
    sessionId,
    courseId,
    courseTitle,
    startDate,
    place,
    capacity,
    confirmed,
    waiting,
};
```

[[Back to Model list]](../README.md#documentation-for-models) [[Back to API list]](../README.md#documentation-for-api-endpoints) [[Back to README]](../README.md)
