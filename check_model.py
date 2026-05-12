import tensorflow as tf

interp = tf.lite.Interpreter("app/src/main/assets/best_float32.tflite")
interp.allocate_tensors()

inp = interp.get_input_details()[0]
out = interp.get_output_details()[0]

print("Input shape: ", inp['shape'])
print("Output shape:", out['shape'])
print("Num classes: ", out['shape'][1] - 4 if out['shape'][1] < out['shape'][2] else out['shape'][2] - 4)
