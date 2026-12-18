$ErrorActionPreference="Stop"
$hostUrl="http://127.0.0.1"
function Wait-ForResult($url,$expected) {
    for ($i=0; $i -lt 240; $i++) {
        $result=Invoke-RestMethod $url
        if ($result -and ($expected -eq "*" -or $result.status -contains $expected)) {return $result}
        Start-Sleep -Milliseconds 500
    }
    throw "Timed out waiting for $expected from $url"
}
Invoke-RestMethod "${hostUrl}:28081/events" | Format-Table
foreach ($success in "true","false") {
    $id=[guid]::NewGuid().ToString()
    $seat=(Invoke-RestMethod "${hostUrl}:28082/events/1/seats" | ForEach-Object {$_} | Where-Object available | Select-Object -First 1).seat
    $request=@{
        Method="Post"
        Uri="${hostUrl}:28082/bookings"
        ContentType="application/json"
        Headers=@{"Idempotency-Key"=$id}
        Body=(@{customer="Ada";concert=1;seat=$seat} | ConvertTo-Json)
    }
    Invoke-RestMethod @request | Format-List
    if ((Invoke-RestMethod @request).id -ne $id) {throw "Retry failed"}
    $payment="${hostUrl}:28083/payments/$id"
    Wait-ForResult $payment "PENDING" | Format-Table
    Invoke-RestMethod -Method Post -Uri "$($payment)?success=$success" | Format-Table
    $expected=if ($success -eq "true") {"CONFIRMED"} else {"CANCELLED"}
    Wait-ForResult "${hostUrl}:28082/bookings/$id" $expected | Format-Table
    Wait-ForResult "${hostUrl}:28084/notifications/$id" "*" | Format-Table
}

