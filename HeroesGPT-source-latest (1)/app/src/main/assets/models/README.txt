ضع هنا ملف النموذج المحلي بصيغة .tflite
Drop a .tflite model file here (e.g. mobile_bert.tflite or any text-classification model).

HEROESGPT will load the FIRST .tflite file it finds in this folder and use it
for simple offline tasks (intent classification / short answers) when there is
no internet connection.

No model file present  ->  the app keeps using the network providers (current behaviour).
