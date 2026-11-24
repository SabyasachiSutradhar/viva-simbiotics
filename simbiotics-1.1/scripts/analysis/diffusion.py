from tools import Sorter, Extracter
import sys
from pandas import DataFrame
import numpy as np; np.random.seed(0)
import seaborn as sns; sns.set()
import matplotlib.pyplot as plt
from copy import deepcopy

file = sys.argv[1]
time_step = sys.argv[2]

extracter = Extracter()
extracter.load(file)
extracter.extract("time_step", time_step)

grid_depths = []
diffusion_rates = []

for entry in extracter.data:
	
	## store grid depth and diffusion rates
	grid_depth = entry["grid_depth"]
	diffusion_rate = entry["dif"]
	if grid_depth not in grid_depths:
		grid_depths.append(grid_depth)
	if diffusion_rate not in diffusion_rates:
		diffusion_rates.append(diffusion_rate)
		
diffusion_rates = sorted(diffusion_rates, key=float) 
grid_depths = sorted(grid_depths, key=float) 

def init_list_of_objects(size):
	list_of_objects = list()
	for i in range(0,size):
		list_of_objects.append( list() ) #different object reference each time
	return list_of_objects
    	
data =  init_list_of_objects(len(grid_depths))


for i in range(len(grid_depths)):
	for j in range(len(diffusion_rates)):
		grid_depth = grid_depths[i]
		dif_rate = diffusion_rates[j]
		
		for entry in extracter.data:
			if entry["dif"] == dif_rate:
				if entry["grid_depth"] == grid_depth:
					data[i].append(entry["stable"])
					print "Adding ["+entry["dif"]+", "+entry["grid_depth"]+", "+entry["stable"]+"]"
					break
					

for i in range(len(data)):
	for j in range(len(data[i])):
		if data[i][j] == "True":
			value = 1.0
		else:
			value = 0.0
		data[i][j] = value

data = np.array(data)

print data
df = DataFrame(data, index=grid_depths, columns=diffusion_rates)

sns.heatmap(df, annot=True)

#data = np.random.rand(10, 12)
#ax = sns.heatmap(data, robust=True, fmt="f", cmap='RdBu_r', vmin=0, vmax=1)
plt.show()
	
#plt.pcolormesh(x, y, intensity)
#plt.colorbar() #need a colorbar to show the intensity scale
#plt.show() #boom
