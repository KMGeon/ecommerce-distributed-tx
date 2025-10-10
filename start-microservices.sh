#!/bin/bash

# Colors for output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

# Function to print colored messages
print_message() {
    echo -e "${GREEN}[INFO]${NC} $1"
}

print_warning() {
    echo -e "${YELLOW}[WARN]${NC} $1"
}

print_error() {
    echo -e "${RED}[ERROR]${NC} $1"
}

print_header() {
    echo -e "${BLUE}================================${NC}"
    echo -e "${BLUE}$1${NC}"
    echo -e "${BLUE}================================${NC}"
}

# Check if Docker is running
check_docker() {
    if ! docker info >/dev/null 2>&1; then
        print_error "Docker is not running. Please start Docker first."
        exit 1
    fi
    print_message "Docker is running ✓"
}

# Start infrastructure
start_infrastructure() {
    print_header "Starting Infrastructure (MySQL & Redis)"
    
    if docker-compose up -d; then
        print_message "Infrastructure started successfully ✓"
        print_message "Waiting 10 seconds for databases to initialize..."
        sleep 10
    else
        print_error "Failed to start infrastructure"
        exit 1
    fi
}

# Start microservice
start_service() {
    local service_name=$1
    local port=$2
    
    print_message "Starting $service_name service on port $port..."
    
    # Kill any existing process on the port
    if lsof -ti:$port >/dev/null 2>&1; then
        print_warning "Port $port is already in use. Killing existing process..."
        kill -9 $(lsof -ti:$port) 2>/dev/null || true
        sleep 2
    fi
    
    # Start the service in background
    cd $service_name
    nohup ./gradlew bootRun > "../logs/${service_name}.log" 2>&1 &
    local pid=$!
    echo $pid > "../logs/${service_name}.pid"
    cd ..
    
    print_message "$service_name started with PID $pid"
    sleep 3
}

# Check service health
check_service_health() {
    local service_name=$1
    local port=$2
    local max_attempts=30
    local attempt=1
    
    print_message "Checking $service_name health on port $port..."
    
    while [ $attempt -le $max_attempts ]; do
        if curl -s -f "http://localhost:$port/actuator/health" >/dev/null 2>&1 || 
           curl -s -f "http://localhost:$port/" >/dev/null 2>&1; then
            print_message "$service_name is healthy ✓"
            return 0
        fi
        
        echo -n "."
        sleep 2
        attempt=$((attempt + 1))
    done
    
    print_warning "$service_name health check failed, but continuing..."
    return 1
}

# Create logs directory
mkdir -p logs

# Main execution
main() {
    print_header "E-Commerce Microservices Startup"
    
    # Check prerequisites
    check_docker
    
    # Start infrastructure
    start_infrastructure
    
    print_header "Starting Microservices"
    
    # Start services
    start_service "order" "8083"
    start_service "point" "8081"
    start_service "product" "8082"
    
    print_header "Health Checks"
    
    # Health checks
    check_service_health "order" "8083"
    check_service_health "point" "8081"
    check_service_health "product" "8082"
    
    print_header "Startup Complete"
    print_message "All microservices are running:"
    echo -e "  ${BLUE}Order Service:${NC}   http://localhost:8083"
    echo -e "  ${BLUE}Point Service:${NC}   http://localhost:8081"
    echo -e "  ${BLUE}Product Service:${NC} http://localhost:8082"
    echo ""
    print_message "Infrastructure:"
    echo -e "  ${BLUE}MySQL:${NC}           localhost:3306"
    echo -e "  ${BLUE}Redis:${NC}           localhost:6379"
    echo ""
    print_message "Logs are available in the 'logs' directory"
    print_message "To stop all services, run: ./stop-microservices.sh"
    echo ""
    print_warning "Press Ctrl+C to stop monitoring (services will continue running)"
    
    # Monitor services
    while true; do
        sleep 30
        for service in order point product; do
            if [ -f "logs/${service}.pid" ]; then
                local pid=$(cat "logs/${service}.pid")
                if ! kill -0 $pid 2>/dev/null; then
                    print_error "$service service (PID $pid) has stopped unexpectedly!"
                fi
            fi
        done
    done
}

# Handle Ctrl+C
trap 'echo -e "\n${GREEN}Services are still running in background${NC}"; exit 0' INT

# Run main function
main