#!/bin/bash

echo "Starting MyMusic Web Application..."
echo

# Check if Java is installed
if ! command -v java &> /dev/null; then
    echo "Error: Java is not installed or not in PATH"
    exit 1
fi

# Check if Maven is installed
if ! command -v mvn &> /dev/null; then
    echo "Error: Maven is not installed or not in PATH"
    exit 1
fi

echo "Building and running the application..."
echo "Using local profile for development..."
echo

# Build and run the application with the local profile
mvn clean spring-boot:run -Plocal

echo
echo "Application stopped."