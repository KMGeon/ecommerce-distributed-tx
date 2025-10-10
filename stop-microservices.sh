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

# Stop service by PID
stop_service() {
    local service_name=$1
    local port=$2
    
    if [ -f "logs/${service_name}.pid" ]; then
        local pid=$(cat "logs/${service_name}.pid")
        if kill -0 $pid 2>/dev/null; then
            print_message "Stopping $service_name (PID $pid)..."
            kill -TERM $pid
            sleep 3
            
            # Force kill if still running
            if kill -0 $pid 2>/dev/null; then
                print_warning "Force stopping $service_name..."
                kill -9 $pid
            fi
            
            print_message "$service_name stopped ✓"
        else
            print_warning "$service_name was not running"
        fi
        rm -f "logs/${service_name}.pid"
    else
        print_warning "No PID file found for $service_name"
    fi
    
    # Kill any process on the port as backup
    if lsof -ti:$port >/dev/null 2>&1; then
        print_message "Killing remaining process on port $port..."
        kill -9 $(lsof -ti:$port) 2>/dev/null || true
    fi
}

# Stop infrastructure
stop_infrastructure() {
    print_header "Stopping Infrastructure"
    
    if docker-compose down; then
        print_message "Infrastructure stopped ✓"
    else
        print_warning "Failed to stop infrastructure (might not be running)"
    fi
}

# Main execution
main() {
    print_header "Stopping E-Commerce Microservices"
    
    # Stop microservices
    stop_service "order" "8083"
    stop_service "point" "8081"
    stop_service "product" "8082"
    
    # Stop infrastructure
    stop_infrastructure
    
    # Clean up logs if requested
    if [ "$1" = "--clean-logs" ]; then
        print_message "Cleaning up log files..."
        rm -rf logs/
        print_message "Log files cleaned ✓"
    fi
    
    print_header "Shutdown Complete"
    print_message "All microservices and infrastructure have been stopped"
    
    if [ "$1" != "--clean-logs" ]; then
        print_message "Log files are preserved in 'logs' directory"
        print_message "Use '--clean-logs' flag to remove them"
    fi
}

# Run main function
main "$@"