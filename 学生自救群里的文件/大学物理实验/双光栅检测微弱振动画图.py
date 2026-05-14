import numpy as np
from scipy.interpolate import make_interp_spline
import matplotlib.pyplot as plt

# Data for the plot 填数据
frequency = np.array([, , , , , , , , ])
amplitude = np.array([, , , , , , , , ])

# Sort the frequency and amplitude data to ensure a strictly increasing sequence
sorted_indices = np.argsort(frequency)
frequency_sorted = frequency[sorted_indices]
amplitude_sorted = amplitude[sorted_indices]

# Create a smooth curve by interpolating the sorted data
frequency_new = np.linspace(frequency_sorted.min(), frequency_sorted.max(), 300)
spl = make_interp_spline(frequency_sorted, amplitude_sorted, k=3)  # B-spline with cubic smoothing
amplitude_smooth = spl(frequency_new)

# Create the plot
plt.figure(figsize=(8, 6))

# Plot the smooth curve
plt.plot(frequency_new, amplitude_smooth, color='b', label='Smoothed Curve')

# Plot the original data points
plt.scatter(frequency_sorted, amplitude_sorted, color='r', label='Data Points', zorder=5)

# Add labels and title
plt.xlabel('Driving Frequency (Hz)')
plt.ylabel('Fork Vibration Amplitude (µm)')
plt.title('Fork Vibration Amplitude vs Driving Frequency (Smoothed with Data Points)')
plt.legend()
plt.grid(True)

# Display the plot
plt.show()
