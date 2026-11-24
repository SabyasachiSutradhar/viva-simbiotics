import pandas as pd
import pylab as plt

class Plotter(object) :
	def __init__(self) :
		self.df = None

	def load(self, file_name) :
		self.df = pd.read_csv(file_name)

	def plotAgainst(self, first_col, second_col) :

		# get data columns as lists
		x = self.df[first_col].tolist()
		y = self.df[second_col].tolist()

		# set the axis labels
		plt.xlabel(first_col)	
		plt.ylabel(second_col)
			
		# other graph settings		
		plt.grid(True)
		#plt.ylim([0, 3])
		
		# plot and show the graph
		plt.plot(x, y, "go", linewidth=5.0)
		plt.show()

