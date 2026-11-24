import matplotlib.pyplot as plt
import matplotlib.animation as animation
import time
import os
from matplotlib import style
import pandas as pd
import threading

	
class LiveGrapher(object):
    #data_file = "results/sample_data.csv"
    fig = None
    style.use('fivethirtyeight')

    def __init__(self, exporter_id, column_id, column_id2, data_file):
        self.fig = plt.figure()
        self.exporter_id = exporter_id.encode("utf-8")
        self.column_id = column_id.encode("utf-8")
        self.column_id2 = column_id2.encode("utf-8")
        self.data_file = data_file.encode("utf-8")
        self.ax1 = plt.subplot2grid((1,1), (0, 0), colspan=1, rowspan=1)

    def animate(self, i) :
        xs = []
        ys = []
        try:
            df = pd.read_csv(self.data_file)
        except Exception, e:
			print "Error! Could not open the data file ["+self.data_file+"] for live plotting (cwd: "+os.getcwd()+")"
			print str(e)
			return
			
        if self.column_id not in df:
			return
			
        x_values = df[self.column_id].tolist()
        self.ax1.clear()
        self.ax1.set_xlabel(self.column_id)
        self.ax1.set_ylabel(self.column_id2)
        ymin = 999999999
        ymax = -999999999
		
        if "AND" in self.column_id2:
			all_ids = self.column_id2.split(" AND ")
			
			for an_id in all_ids:
				if an_id not in df:
					continue
				ys.append(df[an_id].tolist())
				
			for i in range(len(ys)):
				self.ax1.plot(x_values, ys[i], label=all_ids[i])
				current_max = max(ys[i])
				current_min = min(ys[i])
				if current_max > ymax:
					ymax = current_max
				if current_min < ymin:
					ymin = current_min
				
				
        else:
			if self.column_id2 not in df:
				return
			y_values = df[self.column_id2].tolist()
			self.ax1.plot(x_values, y_values, label=self.column_id2)
			current_max = max(y_values)
			if current_max > ymax:
				ymax = current_max
			
        self.ax1.set_ylim([0,ymax+1])
        self.fig.canvas.set_window_title(self.exporter_id)
		
        legend = self.ax1.legend(loc='upper left')


class MultiLiveGrapher(object):
    fig = None
    style.use('fivethirtyeight')

    def __init__(self, exporter_id, column_id, column_id2, all_dirs, data_file):
        self.fig = plt.figure()
        self.exporter_id = exporter_id.encode("utf-8")
        self.column_id = column_id.encode("utf-8")
        self.column_id2 = column_id2.encode("utf-8")
        self.all_dirs = all_dirs
        self.data_file = data_file
        self.ax1 = plt.subplot2grid((1,1), (0, 0), colspan=1, rowspan=1)

    def animate(self, i) :
        xs = []
        ys = []
        
        ymin = 999999999
        ymax = -999999999
        self.ax1.clear()
        for a_dir in self.all_dirs:
			tokenz = self.data_file.split("/")
			new_path = ""
			for i in range(0, len(tokenz)):
				new_path += tokenz[i]+"/"
				if i == len(tokenz)-2:
					new_path += a_dir
			new_path = new_path[:-1]	
			
			try:
				df = pd.read_csv(new_path)
			except Exception, e:
				print "Error! Could not open the data file ["+new_path+"] for live plotting (cwd: "+os.getcwd()+")"
				print str(e)
				continue
				
			descriptor = new_path.split("/")[len(new_path.split("/"))-2]
			if self.column_id not in df:
				return
				
			x_values = df[self.column_id].tolist()
			self.ax1.set_xlabel(self.column_id)
			self.ax1.set_ylabel(self.column_id2)
			
			if "AND" in self.column_id2:
				all_ids = self.column_id2.split(" AND ")
				
				for an_id in all_ids:
					if an_id not in df:
						continue
					ys.append(df[an_id].tolist())
					
				for i in range(len(all_ids)):
					self.ax1.plot(x_values, ys[i], label=all_ids[i]+"_"+descriptor)
					current_max = max(ys[i])
					if current_max > ymax:
						ymax = current_max
						
			else:
				if self.column_id2 not in df:
					return
				y_values = df[self.column_id2].tolist()
				self.ax1.plot(x_values, y_values, label=self.column_id2+"_"+descriptor)
				current_max = max(y_values)
				if current_max > ymax:
					ymax = current_max
			
        self.ax1.set_ylim([0,ymax+1])
        self.fig.canvas.set_window_title(self.exporter_id)
        legend = self.ax1.legend(loc='upper left')
        
        
class MultiGrapher(object):
    fig = None
    style.use('fivethirtyeight')

    def __init__(self, exporter_id, column_id, column_id2, all_dirs, data_file):
        self.fig = plt.figure()
        self.exporter_id = exporter_id.encode("utf-8")
        self.column_id = column_id.encode("utf-8")
        self.column_id2 = column_id2.encode("utf-8")
        self.all_dirs = all_dirs
        self.data_file = data_file
        self.ax1 = plt.subplot2grid((1,1), (0, 0), colspan=1, rowspan=1)

    def plot(self) :
        xs = []
        ys = []
       
        ymin = 999999999
        ymax = -999999999
        self.ax1.clear()
        for a_dir in self.all_dirs:

			tokenz = self.data_file.split("/")
			new_path = ""
			for i in range(0, len(tokenz)):
				new_path += tokenz[i]+"/"
				if i == len(tokenz)-2:
					new_path += a_dir
			new_path = new_path[:-1]	
			
			try:
				df = pd.read_csv(new_path)
			except Exception, e:
				print "Error! Could not open the data file ["+new_path+"] for live plotting (cwd: "+os.getcwd()+")"
				print str(e)
				continue
				
			descriptor = new_path.split("/")[len(new_path.split("/"))-2]
			if self.column_id not in df:
				return
				
			x_values = df[self.column_id].tolist()
			self.ax1.set_xlabel(self.column_id)
			self.ax1.set_ylabel(self.column_id2)
			
			if "AND" in self.column_id2:
				all_ids = self.column_id2.split(" AND ")
				
				for an_id in all_ids:
					if an_id not in df:
						continue
					ys.append(df[an_id].tolist())
					
				for i in range(len(all_ids)):
					self.ax1.plot(x_values, ys[i], label=all_ids[i]+"_"+descriptor)
					current_max = max(ys[i])
					if current_max > ymax:
						ymax = current_max
						
			else:
				if self.column_id2 not in df:
					return
				y_values = df[self.column_id2].tolist()
				self.ax1.plot(x_values, y_values, label=self.column_id2+"_"+descriptor)
				current_max = max(y_values)
				if current_max > ymax:
					ymax = current_max
			
        self.ax1.set_ylim([0,ymax+1])
        self.fig.canvas.set_window_title(self.exporter_id)
        legend = self.ax1.legend(loc='upper left')
