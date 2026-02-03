import { DashboardResponse, CarGenerationsResponse } from '@/types/dashboard';

export const mockDashboardData: DashboardResponse = {
  soldPerformanceViews: [
    { make: 'BMW', model: '3 Series', computedGeneration: 'G20', soldUnits: 245, avgDaysToSell: 28 },
    { make: 'BMW', model: '5 Series', computedGeneration: 'G30', soldUnits: 189, avgDaysToSell: 35 },
    { make: 'Mercedes', model: 'C-Class', computedGeneration: 'W206', soldUnits: 312, avgDaysToSell: 22 },
    { make: 'Mercedes', model: 'E-Class', computedGeneration: 'W214', soldUnits: 156, avgDaysToSell: 42 },
    { make: 'Audi', model: 'A4', computedGeneration: 'B9', soldUnits: 278, avgDaysToSell: 31 },
    { make: 'Audi', model: 'A6', computedGeneration: 'C8', soldUnits: 134, avgDaysToSell: 38 },
    { make: 'Volkswagen', model: 'Golf', computedGeneration: 'Mk8', soldUnits: 423, avgDaysToSell: 18 },
    { make: 'Toyota', model: 'Camry', computedGeneration: 'XV70', soldUnits: 567, avgDaysToSell: 15 },
    { make: 'Honda', model: 'Accord', computedGeneration: '10th Gen', soldUnits: 389, avgDaysToSell: 20 },
    { make: 'Ford', model: 'Mustang', computedGeneration: 'S650', soldUnits: 98, avgDaysToSell: 45 },
  ],
  activity90dViews: [
    { make: 'BMW', model: '3 Series', computedGeneration: 'G20', active: 45, soldLast90d: 67 },
    { make: 'BMW', model: '5 Series', computedGeneration: 'G30', active: 32, soldLast90d: 48 },
    { make: 'Mercedes', model: 'C-Class', computedGeneration: 'W206', active: 58, soldLast90d: 89 },
    { make: 'Mercedes', model: 'E-Class', computedGeneration: 'W214', active: 24, soldLast90d: 35 },
    { make: 'Audi', model: 'A4', computedGeneration: 'B9', active: 51, soldLast90d: 72 },
    { make: 'Audi', model: 'A6', computedGeneration: 'C8', active: 19, soldLast90d: 28 },
  ],
  priceDistributionViews: [
    { make: 'BMW', model: '3 Series', computedGeneration: 'G20', p25: 32000, median: 38500, p75: 45000 },
    { make: 'BMW', model: '5 Series', computedGeneration: 'G30', p25: 42000, median: 52000, p75: 65000 },
    { make: 'Mercedes', model: 'C-Class', computedGeneration: 'W206', p25: 35000, median: 42000, p75: 52000 },
    { make: 'Mercedes', model: 'E-Class', computedGeneration: 'W214', p25: 48000, median: 58000, p75: 72000 },
    { make: 'Audi', model: 'A4', computedGeneration: 'B9', p25: 30000, median: 36000, p75: 43000 },
    { make: 'Audi', model: 'A6', computedGeneration: 'C8', p25: 40000, median: 48000, p75: 58000 },
  ],
};

export const mockCarGenerations: CarGenerationsResponse = {
  BMW: {
    '3 Series': [
      { generation: 'E90', startYear: 2005, endYear: 2013 },
      { generation: 'F30', startYear: 2012, endYear: 2019 },
      { generation: 'G20', startYear: 2019, endYear: 2025 },
    ],
    '5 Series': [
      { generation: 'E60', startYear: 2003, endYear: 2010 },
      { generation: 'F10', startYear: 2010, endYear: 2017 },
      { generation: 'G30', startYear: 2017, endYear: 2025 },
    ],
  },
  Mercedes: {
    'C-Class': [
      { generation: 'W204', startYear: 2007, endYear: 2014 },
      { generation: 'W205', startYear: 2014, endYear: 2021 },
      { generation: 'W206', startYear: 2021, endYear: 2025 },
    ],
    'E-Class': [
      { generation: 'W212', startYear: 2009, endYear: 2016 },
      { generation: 'W213', startYear: 2016, endYear: 2023 },
      { generation: 'W214', startYear: 2023, endYear: 2025 },
    ],
  },
  Audi: {
    A4: [
      { generation: 'B8', startYear: 2008, endYear: 2016 },
      { generation: 'B9', startYear: 2016, endYear: 2025 },
    ],
    A6: [
      { generation: 'C7', startYear: 2011, endYear: 2018 },
      { generation: 'C8', startYear: 2018, endYear: 2025 },
    ],
  },
};
